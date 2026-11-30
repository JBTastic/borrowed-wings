//! Server-side flight control: allow, charge and end the flight of every player each tick (the
//! Java mod's `FlightController`, `PlayerFlight`, `Restrictions` and `XpBridge`).
use super::config::ConfigManager;
use super::logic::{
    CombatLock, FlightEvent, FlightInput, FlightPhase, FlightSession, ModConfig, MotionPredictor,
    XpAccount, remaining, resources, xp,
};
use super::texts::tr;
use super::world::{Fluid, Status, World};
use mod_api::Text;
use std::collections::HashMap;
use std::sync::Arc;

const SECONDS_PER_TICK: f64 = 0.05;
/// Larger jumps per tick are teleports and cost nothing.
const TELEPORT_DISTANCE: f64 = 20.0;
const STATUS_INTERVAL_TICKS: i64 = 10;
const START_TICKS_IGNORED: i32 = 10;

/// Runtime state of a player (not saved; created anew on login).
struct PlayerFlight {
    settings: Arc<ModConfig>,
    session: FlightSession,
    combat: CombatLock,
    motion: MotionPredictor,
    account: Option<XpAccount>,
    last_position: Option<[f64; 3]>,
    sink_effect_applied: bool,
    last_sent_phase: Option<FlightPhase>,
    /// Ticks since the flight started; the first ticks (double jump, climbing) are not measured.
    flight_ticks: i32,
}

impl PlayerFlight {
    fn new(settings: Arc<ModConfig>) -> Self {
        Self {
            session: FlightSession::new(settings.rules()),
            combat: CombatLock::new(settings.combat_lock_ticks(), settings.attack_locks())
                .expect("validated in ModConfig::new"),
            motion: MotionPredictor::new(),
            settings,
            account: None,
            last_position: None,
            sink_effect_applied: false,
            last_sent_phase: None,
            flight_ticks: 0,
        }
    }
}

/// Every player's flight. `tick` is the server tick counter of the last finished tick, as the
/// Java mod's `tick` (set in `END_SERVER_TICK`, read by the damage and attack events).
#[derive(Default)]
pub struct Controller {
    players: HashMap<u128, PlayerFlight>,
    settings: Arc<ModConfig>,
    generation: u64,
    tick: i64,
}

impl Controller {
    /// Takes over a newly applied config: new settings apply to everyone immediately.
    pub fn sync(&mut self, config: &ConfigManager) {
        let (settings, generation) = config.current();
        if generation != self.generation {
            self.generation = generation;
            self.settings = settings;
            self.players.clear();
        }
    }

    #[cfg(test)]
    pub fn tick(&self) -> i64 {
        self.tick
    }

    fn state(&mut self, p: u128) -> &mut PlayerFlight {
        let settings = &self.settings;
        self.players
            .entry(p)
            .or_insert_with(|| PlayerFlight::new(settings.clone()))
    }

    pub fn forget(&mut self, p: u128) {
        self.players.remove(&p);
    }

    /// Hit by a living entity other than themselves at `tick`.
    pub fn damaged_by_entity(&mut self, p: u128, tick: i64) {
        self.state(p).combat.on_damaged_by_entity(tick);
    }

    /// Attacked an entity at `tick`.
    pub fn attacked(&mut self, p: u128, tick: i64) {
        self.state(p).combat.on_attack(tick);
    }

    /// Current flight phase of a player (for /flight).
    pub fn phase_of(&self, p: u128) -> FlightPhase {
        self.players
            .get(&p)
            .map_or(FlightPhase::Idle, |f| f.session.phase())
    }

    /// How long the player could hover with the current supply (for /flight).
    pub fn hover_seconds(&self, world: &dyn World, p: u128) -> f64 {
        let s = self.players.get(&p).map_or(&self.settings, |f| &f.settings);
        let food = world.food(p).unwrap_or_default();
        let hunger = remaining::hunger_available(
            food.level,
            food.saturation,
            food.exhaustion,
            s.limits().food_floor(),
        );
        remaining::seconds(
            s.mode(),
            total_points(world, p) as f64,
            hunger,
            s.costs().xp.per_second(),
            s.costs().hunger.per_second(),
        )
    }

    /// End of a server tick: `tick` is the server's tick counter.
    pub fn server_tick(&mut self, world: &mut dyn World, banned: &[super::logic::Uuid], tick: i64) {
        self.tick = tick;
        for p in world.players() {
            if world.creative_or_spectator(p) {
                self.players.remove(&p);
                continue;
            }
            let tick = self.tick;
            let banned = banned.contains(&super::logic::Uuid::from_u128(p));
            let f = self.state(p);
            tick_player(world, p, f, banned, tick);
        }
    }
}

/// Exact XP as a total number of points (vanilla keeps the progress within a level as a float).
pub fn total_points(world: &dyn World, p: u128) -> i64 {
    let Some(e) = world.experience(p) else {
        return 0;
    };
    let level = e.level.max(0);
    // Math.round(float): floor(x + 0.5f), in float
    let into = (e.progress * e.needed as f32 + 0.5).floor() as i64;
    xp::total_points_for_level(level).unwrap_or(0) + into.max(0)
}

fn set_total_points(world: &mut dyn World, p: u128, after: i64) {
    let level = xp::level_for_total_points(after).unwrap_or(0);
    let into = xp::points_into_level(after).unwrap_or(0);
    world.set_experience(p, level, into as i32);
}

/// Are the player's feet or head in the fluid? Checks the blocks directly instead of relying
/// on vanilla's water flag (which is only updated during the entity tick).
fn in_fluid(world: &dyn World, p: u128, fluid: Fluid) -> bool {
    let block = |v: [f64; 3]| {
        [
            v[0].floor() as i32,
            v[1].floor() as i32,
            v[2].floor() as i32,
        ]
    };
    let feet = world
        .position(p)
        .is_some_and(|pos| world.fluid_at(p, block([pos[0], pos[1] + 0.1, pos[2]]), fluid));
    feet || world
        .eye_position(p)
        .is_some_and(|eyes| world.fluid_at(p, block(eyes), fluid))
}

fn tick_player(world: &mut dyn World, p: u128, f: &mut PlayerFlight, banned: bool, tick: i64) {
    let settings = f.settings.clone();
    let abilities = world.abilities(p).unwrap_or_default();
    let food = world.food(p).unwrap_or_default();

    // Movement since the last tick
    let pos = world.position(p);
    let mut horizontal = 0.0;
    let mut dy = 0.0;
    if let (Some(pos), Some(last)) = (pos, f.last_position) {
        let dx = pos[0] - last[0];
        let dz = pos[2] - last[2];
        dy = pos[1] - last[1];
        horizontal = (dx * dx + dz * dz).sqrt();
        if horizontal + dy.abs() > TELEPORT_DISTANCE {
            horizontal = 0.0;
            dy = 0.0;
        }
    }
    if pos.is_some() {
        f.last_position = pos;
    }

    // Track XP exactly; if XP changes from outside (orbs, commands), reset the account
    let xp_points = total_points(world, p);
    if f.account.as_ref().is_none_or(|a| a.points() != xp_points) {
        f.account = XpAccount::new(xp_points).ok();
    }
    let available_xp = f.account.as_ref().map_or(0.0, XpAccount::available);

    let costs = settings.costs();
    let xp_cost = costs
        .xp
        .cost(SECONDS_PER_TICK, horizontal, dy)
        .unwrap_or(0.0);
    let hunger_cost = costs
        .hunger
        .cost(SECONDS_PER_TICK, horizontal, dy)
        .unwrap_or(0.0);
    let limits = settings.limits();
    let plan = resources::plan(
        settings.mode(),
        xp_points,
        food.level,
        limits,
        xp_cost,
        hunger_cost,
    );
    let can_start = resources::can_start(settings.mode(), xp_points, food.level, limits);
    let restricted = banned
        || (settings.block_in_water() && in_fluid(world, p, Fluid::Water))
        || (settings.block_in_lava() && in_fluid(world, p, Fluid::Lava))
        || (settings.block_while_riding() && world.is_passenger(p))
        || f.combat.is_locked(tick);

    let hunger_available = remaining::hunger_available(
        food.level,
        food.saturation,
        food.exhaustion,
        limits.food_floor(),
    );
    // Consumption predicted from the movement (hover consumption until there are samples)
    let xp_rate = f.motion.rate_per_second(&costs.xp).unwrap_or(0.0);
    let hunger_rate = f.motion.rate_per_second(&costs.hunger).unwrap_or(0.0);
    let remaining = remaining::seconds(
        settings.mode(),
        available_xp,
        hunger_available,
        xp_rate,
        hunger_rate,
    );

    let out = f.session.tick(&FlightInput {
        flying_requested: abilities.flying,
        can_start,
        empty: plan.empty,
        remaining_seconds: remaining,
        restricted,
        on_ground: world.on_ground(p),
    });

    for event in &out.events {
        on_event(world, p, f, *event, remaining);
    }

    if out.phase == FlightPhase::Flying {
        f.flight_ticks += 1;
        if f.flight_ticks > START_TICKS_IGNORED {
            let _ = f.motion.add(horizontal, dy);
        }
        if plan.xp > 0.0
            && let Some(account) = f.account.as_mut()
        {
            let before = account.points();
            let _ = account.charge(plan.xp);
            if account.points() != before {
                set_total_points(world, p, account.points());
            }
        }
        if plan.hunger > 0.0 {
            world.add_exhaustion(p, plan.hunger as f32);
        }
    }

    let mut may_fly = abilities.may_fly;
    let mut flying = abilities.flying;
    let mut changed = false;
    if may_fly != out.may_fly {
        may_fly = out.may_fly;
        changed = true;
    }
    if !out.may_fly && flying {
        flying = false;
        changed = true;
    }
    if changed {
        world.set_flight(p, may_fly, flying);
    }
    if out.reset_fall_distance {
        world.reset_fall_distance(p);
    }
    send_status(world, p, f, out.phase, remaining, tick);
}

/// HUD data for the client: immediately on a phase change, otherwise every 10 ticks while flying.
fn send_status(
    world: &mut dyn World,
    p: u128,
    f: &mut PlayerFlight,
    phase: FlightPhase,
    remaining: f64,
    tick: i64,
) {
    let changed = Some(phase) != f.last_sent_phase;
    let periodic = phase != FlightPhase::Idle && tick % STATUS_INTERVAL_TICKS == 0;
    if !(changed || periodic) {
        return;
    }
    let rules = f.settings.rules();
    let sent = world.send_status(
        p,
        Status {
            phase,
            remaining_seconds: remaining as f32,
            warn_first: rules.warn_first_seconds() as f32,
            warn_second: rules.warn_second_seconds() as f32,
        },
    );
    if sent {
        f.last_sent_phase = Some(phase);
    }
}

/// "Flight ends in N s"
pub fn warning_text(remaining: f64) -> Text {
    tr(
        "message.borrowed_wings.warn",
        "Flight ends in %s s",
        vec![Text::literal((remaining.ceil() as i32).to_string())],
    )
}

fn on_event(
    world: &mut dyn World,
    p: u128,
    f: &mut PlayerFlight,
    event: FlightEvent,
    remaining: f64,
) {
    match event {
        FlightEvent::Started => {
            f.motion.reset();
            f.flight_ticks = 0;
        }
        FlightEvent::Stopped => {}
        FlightEvent::WarnFirst | FlightEvent::WarnSecond => {
            world.action_bar(p, warning_text(remaining));
            world.play_pling(
                p,
                if event == FlightEvent::WarnFirst {
                    1.0
                } else {
                    0.6
                },
            );
        }
        FlightEvent::SinkingStarted => {
            world.add_slow_falling(p, f.settings.rules().sink_ticks() + 5);
            f.sink_effect_applied = true;
            world.action_bar(
                p,
                tr(
                    "message.borrowed_wings.sinking",
                    "Your wings give out!",
                    vec![],
                ),
            );
            world.play_pling(p, 0.5);
        }
        FlightEvent::SinkingEnded => {
            if f.sink_effect_applied {
                world.remove_slow_falling(p);
                f.sink_effect_applied = false;
            }
        }
    }
}

/// Vanilla skips fall damage as soon as a player is ALLOWED to fly (`mayfly`), the creative
/// rule. In survival, fall damage should only be skipped while actually flying (the Java mod's
/// `PlayerFallDamageMixin`). Horizon tells about such a skipped landing (`player_flyable_fall`);
/// this applies the damage vanilla would have dealt: `LivingEntity.calculateFallDamage`.
pub fn flyable_fall(world: &mut dyn World, p: u128, distance: f64, multiplier: f32) {
    let Some(a) = world.abilities(p) else {
        return;
    };
    if a.invulnerable || a.flying {
        return;
    }
    let safe = world
        .attribute(p, "minecraft:safe_fall_distance")
        .unwrap_or(3.0);
    let factor = world
        .attribute(p, "minecraft:fall_damage_multiplier")
        .unwrap_or(1.0);
    let power = distance + 1.0e-6 - safe;
    let damage = (power * f64::from(multiplier) * factor).floor() as i32;
    if damage > 0 {
        world.hurt_by_fall(p, damage as f32);
    }
}

#[cfg(test)]
#[path = "flight_tests.rs"]
mod tests;
