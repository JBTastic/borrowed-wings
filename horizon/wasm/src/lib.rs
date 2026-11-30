//! Borrowed Wings for Horizon: creative-style flight in survival, paid for with XP and/or
//! hunger while you fly. A port of the Fabric mod in `java/` (same behaviour, config file,
//! commands and HUD; the differences are listed in `horizon/README.md`).
//!
//! The same source is built natively (this package, `horizon/native`) and to WebAssembly
//! (`horizon/wasm`, a copy made by `horizon/sync.sh`). It only uses API calls that exist on
//! both.
//!
//! - `logic/`: the game-independent logic, copied from `rust/core` (tested against `spec/`).
//! - `flight.rs`: the server-side flight controller, on the [`world::World`] view of the game.
//! - `commands.rs`, `config.rs`: `/flight`, `/borrowedwings ...` and `config/borrowed_wings.json`.
//! - `client.rs`, `net.rs`: the flight timer next to the hotbar and its status payload.
//! - this file: the hooks that connect them to the game.
#![deny(unsafe_code)]

mod client;
mod commands;
mod config;
mod flight;
mod logic;
mod net;
mod texts;
mod world;

#[cfg(test)]
mod fake_world;

use commands::{AMOUNT_ARGUMENT, AmountArgument, Arg, Ctx, MODE_ARGUMENT, ModeArgument};
use config::{ConfigManager, HostStore, MOD_ID};
use flight::Controller;
use mod_api::{
    AttackEntityEvent, ClientHost, ClientInformationUpdatedEvent, ClientPlayerLoggingOutEvent,
    ClientTickPostEvent, CommandArgumentValue, CommandSource, Config, ConfigKind,
    ConfigLoadingEvent, ConfigReloadingEvent, Flow, GuiLayer, GuiLayerDrawEvent, GuiLayerPlacement,
    Hooks, HostSide, LevelRandomHost, LivingDamagePostEvent, PlayerFlyableFallEvent,
    PlayerLoggedOutEvent, PlayerRespawnedEvent, RegisterCommandsEvent, RegisterConfigsEvent,
    RegisterGuiLayersEvent, Registrar, RegistrationContext, RunModCommandEvent, ServerHost,
    ServerTickEvent, ServerTickPhase,
};
use std::collections::HashMap;
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::{Mutex, MutexGuard};
use world::{HostWorld, World};

/// A hit on a player by an entity, kept until the end of the tick (the damage hook only gets
/// a level host, without entity lookups).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
struct Hit {
    victim: i32,
    causing: i32,
    tick: i64,
}

/// One instance serves the server thread and the window, so all state is behind locks. No
/// lock is held across a host call that can fire one of these hooks again (hurting a player
/// fires `living_damage_post`, which only takes `hits`).
#[derive(Default)]
struct Mod {
    config: ConfigManager,
    flight: Mutex<Controller>,
    /// The server tick counter, also readable from the damage hook.
    tick: AtomicI64,
    hits: Mutex<Vec<Hit>>,
    /// Client language per player, for the decimal comma in command output.
    languages: Mutex<HashMap<u128, String>>,
    /// The tests' config file (`mod_api::testing::FakeHost` has no config-file service).
    #[cfg(test)]
    store: Option<std::sync::Arc<dyn config::ConfigStore + Send + Sync>>,
}

fn lock<T>(m: &Mutex<T>) -> MutexGuard<'_, T> {
    m.lock().unwrap_or_else(|e| e.into_inner())
}

impl Mod {
    fn config_file(&self, mod_id: &str, file: &str, text: &str) {
        if mod_id != MOD_ID || file != config::FILE {
            return;
        }
        for warning in self.config.loaded(text) {
            config::log_warning(&warning);
        }
    }

    /// End of a server tick: the hits of this tick, then every player's flight.
    fn end_of_tick(&self, world: &mut dyn World) {
        let tick = self.tick.load(Ordering::Relaxed) + 1;
        let hits = std::mem::take(&mut *lock(&self.hits));
        let banned = self.config.get().banned_players().to_vec();
        let mut flight = lock(&self.flight);
        flight.sync(&self.config);
        let by_entity: HashMap<i32, u128> = world
            .players()
            .into_iter()
            .filter_map(|p| Some((world.entity_id(p)?, p)))
            .collect();
        for hit in hits {
            let Some(&victim) = by_entity.get(&hit.victim) else {
                continue;
            };
            // Java: `source.getEntity() instanceof LivingEntity attacker && attacker != player`.
            // An attacker that is gone by now (an exploded creeper) counts as living.
            if hit.causing != hit.victim && world.is_living(hit.causing) != Some(false) {
                flight.damaged_by_entity(victim, hit.tick);
            }
        }
        flight.server_tick(world, &banned, tick);
        self.tick.store(tick, Ordering::Relaxed);
    }

    fn command(
        &self,
        host: &mut dyn ServerHost,
        source: &CommandSource,
        literals: &[String],
        arg: &dyn Fn(&str) -> Option<Arg>,
    ) -> Option<Vec<mod_api::Text>> {
        let player = match source {
            CommandSource::Player { player, .. } => Some(player.uuid()),
            _ => None,
        };
        let language = player.and_then(|p| lock(&self.languages).get(&p).cloned());
        #[cfg(test)]
        let store: Box<dyn config::ConfigStore> = match &self.store {
            Some(store) => Box::new(store.clone()),
            None => Box::new(HostStore(host.config_files())),
        };
        #[cfg(not(test))]
        let store: Box<dyn config::ConfigStore> = Box::new(HostStore(host.config_files()));
        let world = HostWorld { host };
        let ctx = Ctx {
            world: &world,
            controller: &self.flight,
            config: &self.config,
            store: &*store,
            player,
            language: language.as_deref(),
        };
        commands::execute(&ctx, literals, arg)
    }
}

/// A command argument as the commands module reads it.
fn argument(value: &CommandArgumentValue) -> Option<Arg> {
    match value {
        CommandArgumentValue::Custom { value, .. } | CommandArgumentValue::String(value) => {
            Some(Arg::Text(value.clone()))
        }
        CommandArgumentValue::Number(n) => Some(Arg::Text(format!("{n:?}"))),
        CommandArgumentValue::Player(p) => Some(Arg::Player(p.uuid())),
        _ => None,
    }
}

#[mod_api::horizon_mod]
impl Hooks for Mod {
    fn register(&self, r: &mut dyn Registrar, _: &RegistrationContext) {
        net::register(r);
        r.register_command_argument(MODE_ARGUMENT, ModeArgument);
        r.register_command_argument(AMOUNT_ARGUMENT, AmountArgument);
    }

    /// `config/borrowed_wings.json`, read by the window and by a dedicated server (a single
    /// player's server thread shares the window's), written with the defaults when missing.
    fn register_configs(&self, _: HostSide, event: &mut RegisterConfigsEvent<'_>) {
        let default = config::file_text(&logic::ModConfig::default());
        event
            .configs
            .push(Config::new(MOD_ID, ConfigKind::Common, &default).file(config::FILE));
    }

    fn config_loading(&self, _: HostSide, event: &mut ConfigLoadingEvent<'_>) {
        let c = event.config;
        self.config_file(&c.mod_id, &c.file, &c.text);
    }

    /// The file changed on disk: applied right away (the Java mod needs `/borrowedwings reload`).
    fn config_reloading(&self, _: HostSide, event: &mut ConfigReloadingEvent<'_>) {
        let c = event.config;
        self.config_file(&c.mod_id, &c.file, &c.text);
    }

    fn register_commands(&self, _: &mut dyn ServerHost, event: &mut RegisterCommandsEvent<'_>) {
        event.commands.extend(commands::usages());
    }

    fn run_mod_command(
        &self,
        host: &mut dyn ServerHost,
        event: &mut RunModCommandEvent<'_>,
    ) -> Flow {
        let command = event.command;
        let arg = |name: &str| command.argument(name).and_then(argument);
        let Some(lines) = self.command(host, event.source, &command.literals, &arg) else {
            return Flow::Continue;
        };
        for line in lines {
            let _ = host.commands().feedback(line);
        }
        Flow::Cancel
    }

    fn server_tick(&self, host: &mut dyn ServerHost, event: &mut ServerTickEvent<'_>) {
        if matches!(event.phase, ServerTickPhase::ServerTickEnd { .. }) {
            self.end_of_tick(&mut HostWorld { host });
        }
    }

    fn living_damage_post(
        &self,
        _: &mut dyn LevelRandomHost,
        event: &mut LivingDamagePostEvent<'_>,
    ) {
        if event.kind == "minecraft:player" && event.source.causing != 0 {
            lock(&self.hits).push(Hit {
                victim: event.entity,
                causing: event.source.causing,
                tick: self.tick.load(Ordering::Relaxed),
            });
        }
    }

    fn attack_entity(&self, host: &mut dyn ServerHost, _: &mut AttackEntityEvent<'_>) -> Flow {
        if let Some(player) = host.players().acting_player() {
            let tick = self.tick.load(Ordering::Relaxed);
            lock(&self.flight).attacked(player.uuid(), tick);
        }
        Flow::Continue
    }

    fn player_flyable_fall(
        &self,
        host: &mut dyn ServerHost,
        event: &mut PlayerFlyableFallEvent<'_>,
    ) {
        flight::flyable_fall(
            &mut HostWorld { host },
            event.player,
            event.distance,
            event.multiplier,
        );
    }

    fn player_logged_out(&self, _: &mut dyn ServerHost, event: &mut PlayerLoggedOutEvent<'_>) {
        lock(&self.flight).forget(event.player);
        lock(&self.languages).remove(&event.player);
    }

    fn player_respawned(&self, _: &mut dyn ServerHost, event: &mut PlayerRespawnedEvent<'_>) {
        lock(&self.flight).forget(event.player);
    }

    fn client_information_updated(
        &self,
        _: &mut dyn ServerHost,
        event: &mut ClientInformationUpdatedEvent<'_>,
    ) {
        lock(&self.languages).insert(event.player, event.new.language.clone());
    }

    fn register_gui_layers(&self, _: &RegistrationContext, event: &mut RegisterGuiLayersEvent<'_>) {
        event.layers.push(GuiLayer {
            id: client::LAYER.to_owned(),
            placement: GuiLayerPlacement::Above("minecraft:hotbar".to_owned()),
        });
    }

    fn gui_layer_draw(&self, host: &dyn ClientHost, event: &mut GuiLayerDrawEvent<'_>) {
        if event.layer != client::LAYER {
            return;
        }
        let hud_enabled = self.config.get().hud_enabled();
        let main_hand_left = host.gui_options().main_hand_left;
        client::state().draw(event.draw, hud_enabled, main_hand_left);
    }

    fn client_tick_post(&self, host: &mut dyn ClientHost, _: &mut ClientTickPostEvent) {
        if !host.is_paused() {
            client::state().tick();
        }
    }

    fn client_player_logging_out(
        &self,
        _: &mut dyn ClientHost,
        _: &mut ClientPlayerLoggingOutEvent,
    ) {
        client::state().clear();
    }
}

#[cfg(test)]
#[path = "hooks_tests.rs"]
mod hooks_tests;
