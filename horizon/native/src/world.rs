//! The game as the flight controller sees it, one player (by UUID) at a time.
//!
//! The controller (`flight.rs`) and the commands only talk to this trait, so they are tested
//! with a plain in-memory double (`tests/support` in `flight.rs`), and [`HostWorld`] maps it
//! onto Horizon's `ServerHost`. `mod_api::testing::FakeHost` does not model abilities, XP,
//! food, positions or effects, which is why the controller is not tested through it directly.
use super::logic::FlightPhase;
use super::net::{STATUS, StatusPayload};
use mod_api::{ActiveEffect, EntityRef, PlayerRef, ServerHost, SoundSource, Text, VarInt};

/// The abilities the mod reads (vanilla `Abilities`).
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Abilities {
    pub flying: bool,
    pub may_fly: bool,
    pub invulnerable: bool,
}

/// `Player.experienceLevel`, `experienceProgress` and `getXpNeededForNextLevel()`.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Experience {
    pub level: i32,
    pub progress: f32,
    pub needed: i32,
}

/// Vanilla `FoodData`.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Food {
    pub level: i32,
    pub saturation: f32,
    pub exhaustion: f32,
}

impl Default for Food {
    fn default() -> Self {
        Self {
            level: 20,
            saturation: 5.0,
            exhaustion: 0.0,
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Fluid {
    Water,
    Lava,
}

/// What the HUD needs (the Java mod's `FlightStatusPayload`).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Status {
    pub phase: FlightPhase,
    pub remaining_seconds: f32,
    pub warn_first: f32,
    pub warn_second: f32,
}

pub trait World {
    /// UUIDs of the players on the server.
    fn players(&self) -> Vec<u128>;
    fn creative_or_spectator(&self, p: u128) -> bool;
    /// The player's entity id (`Entity.getId`).
    fn entity_id(&self, p: u128) -> Option<i32>;
    fn name(&self, p: u128) -> Option<String>;
    fn abilities(&self, p: u128) -> Option<Abilities>;
    /// Sets `mayfly` and `flying` and tells the client (`onUpdateAbilities`).
    fn set_flight(&mut self, p: u128, may_fly: bool, flying: bool);
    fn position(&self, p: u128) -> Option<[f64; 3]>;
    fn eye_position(&self, p: u128) -> Option<[f64; 3]>;
    fn on_ground(&self, p: u128) -> bool;
    fn is_passenger(&self, p: u128) -> bool;
    /// Is the fluid at this block (`level.getFluidState(pos).is(tag)`)?
    fn fluid_at(&self, p: u128, block: [i32; 3], fluid: Fluid) -> bool;
    fn experience(&self, p: u128) -> Option<Experience>;
    /// `setExperienceLevels(level)` then `setExperiencePoints(points)`.
    fn set_experience(&mut self, p: u128, level: i32, points: i32);
    fn food(&self, p: u128) -> Option<Food>;
    fn add_exhaustion(&mut self, p: u128, amount: f32);
    fn reset_fall_distance(&mut self, p: u128);
    fn action_bar(&mut self, p: u128, line: Text);
    /// The note block "pling" for this player only.
    fn play_pling(&mut self, p: u128, pitch: f32);
    /// Slow falling, amplifier 0, no particles, with icon.
    fn add_slow_falling(&mut self, p: u128, ticks: i32);
    fn remove_slow_falling(&mut self, p: u128);
    /// Sends the HUD status; false when the client cannot receive it (no mod there).
    fn send_status(&mut self, p: u128, status: Status) -> bool;
    /// Whether the entity is a living one; `None` when it is gone.
    fn is_living(&self, entity_id: i32) -> Option<bool>;
    fn attribute(&self, p: u128, id: &str) -> Option<f64>;
    /// Fall damage (`minecraft:fall`) with the small/big fall sound before it.
    fn hurt_by_fall(&mut self, p: u128, amount: f32);
}

/// [`World`] on Horizon's server host.
pub struct HostWorld<'a> {
    pub host: &'a mut dyn ServerHost,
}

impl HostWorld<'_> {
    fn player(&self, p: u128) -> Option<PlayerRef> {
        self.host.player(p)
    }

    fn entity(&self, p: u128) -> Option<EntityRef> {
        self.player(p).map(PlayerRef::entity)
    }
}

const PLING: &str = "minecraft:block.note_block.pling";
const SLOW_FALLING: &str = "minecraft:slow_falling";

impl World for HostWorld<'_> {
    fn players(&self) -> Vec<u128> {
        self.host
            .players()
            .server_players()
            .into_iter()
            .map(PlayerRef::uuid)
            .collect()
    }

    fn creative_or_spectator(&self, p: u128) -> bool {
        let Some(player) = self.player(p) else {
            return false;
        };
        player.is_creative(&*self.host) == Some(true)
            || player.is_spectator(&*self.host) == Some(true)
    }

    fn entity_id(&self, p: u128) -> Option<i32> {
        self.entity(p).map(|e| e.id() as i32)
    }

    fn name(&self, p: u128) -> Option<String> {
        self.player(p)?.name(&*self.host)
    }

    fn abilities(&self, p: u128) -> Option<Abilities> {
        let a = self.player(p)?.abilities(&*self.host)?;
        Some(Abilities {
            flying: a.flying,
            may_fly: a.may_fly,
            invulnerable: a.invulnerable,
        })
    }

    fn set_flight(&mut self, p: u128, may_fly: bool, flying: bool) {
        let Some(player) = self.player(p) else {
            return;
        };
        let Some(mut a) = player.abilities(&*self.host) else {
            return;
        };
        a.may_fly = may_fly;
        a.flying = flying;
        player.set_abilities(self.host, a);
    }

    fn position(&self, p: u128) -> Option<[f64; 3]> {
        self.entity(p)?.position(&*self.host)
    }

    fn eye_position(&self, p: u128) -> Option<[f64; 3]> {
        self.entity(p)?.eye_position(&*self.host)
    }

    fn on_ground(&self, p: u128) -> bool {
        self.entity(p)
            .and_then(|e| e.on_ground(&*self.host))
            .unwrap_or(false)
    }

    fn is_passenger(&self, p: u128) -> bool {
        self.entity(p)
            .and_then(|e| e.is_passenger(&*self.host))
            .unwrap_or(false)
    }

    fn fluid_at(&self, p: u128, block: [i32; 3], fluid: Fluid) -> bool {
        let Some(level) = self.player(p).and_then(|pl| pl.level(&*self.host)) else {
            return false;
        };
        let Some(state) = level.fluid_state(&*self.host, block) else {
            return false;
        };
        if state.is_empty() {
            return false;
        }
        let tag = match fluid {
            Fluid::Water => "minecraft:water",
            Fluid::Lava => "minecraft:lava",
        };
        let id = state.fluid.id(&*self.host);
        self.host.fluid_in_tag(&id, tag) == Some(true)
    }

    fn experience(&self, p: u128) -> Option<Experience> {
        let player = self.player(p)?;
        let e = player.experience(&*self.host)?;
        let needed = player.xp_needed_for_next_level(&*self.host)?;
        Some(Experience {
            level: e.level,
            progress: e.progress,
            needed,
        })
    }

    fn set_experience(&mut self, p: u128, level: i32, points: i32) {
        if let Some(player) = self.player(p) {
            player.set_experience_levels(self.host, level);
            player.set_experience_points(self.host, points);
        }
    }

    fn food(&self, p: u128) -> Option<Food> {
        let f = self.player(p)?.food(&*self.host)?;
        Some(Food {
            level: f.level,
            saturation: f.saturation,
            exhaustion: f.exhaustion,
        })
    }

    fn add_exhaustion(&mut self, p: u128, amount: f32) {
        if let Some(player) = self.player(p) {
            player.add_exhaustion(self.host, amount);
        }
    }

    fn reset_fall_distance(&mut self, p: u128) {
        if let Some(entity) = self.entity(p) {
            entity.reset_fall_distance(self.host);
        }
    }

    fn action_bar(&mut self, p: u128, line: Text) {
        if let Some(player) = self.player(p) {
            let _ = player.action_bar(self.host, line);
        }
    }

    fn play_pling(&mut self, p: u128, pitch: f32) {
        if let Some(player) = self.player(p) {
            player.play_sound(self.host, PLING, SoundSource::Players, 1.0, pitch);
        }
    }

    fn add_slow_falling(&mut self, p: u128, ticks: i32) {
        let Some(key) = self.host.effect_key(SLOW_FALLING) else {
            return;
        };
        let Some(living) = self.entity(p).and_then(|e| self.host.living(e)) else {
            return;
        };
        living.add_effect(
            self.host,
            &ActiveEffect::new(key, ticks, 0, false, false, true),
        );
    }

    fn remove_slow_falling(&mut self, p: u128) {
        let Some(key) = self.host.effect_key(SLOW_FALLING) else {
            return;
        };
        if let Some(living) = self.entity(p).and_then(|e| self.host.living(e)) {
            living.remove_effect(self.host, key);
        }
    }

    fn send_status(&mut self, p: u128, status: Status) -> bool {
        let (Some(player), Some(token)) = (self.player(p), STATUS.get()) else {
            return false;
        };
        let payload = StatusPayload {
            phase: VarInt(status.phase as i32),
            remaining_seconds: status.remaining_seconds,
            warn_first: status.warn_first,
            warn_second: status.warn_second,
        };
        token.send(self.host, player, &payload).is_ok()
    }

    fn is_living(&self, entity_id: i32) -> Option<bool> {
        let entity = self.host.entity(u32::try_from(entity_id).ok()?)?;
        Some(self.host.living(entity).is_some())
    }

    fn attribute(&self, p: u128, id: &str) -> Option<f64> {
        let living = self.host.living(self.entity(p)?)?;
        living.attribute_value(&*self.host, id)
    }

    fn hurt_by_fall(&mut self, p: u128, amount: f32) {
        let Some(entity) = self.entity(p) else {
            return;
        };
        if let (Some(level), Some(at)) = (
            self.player(p).and_then(|pl| pl.level(&*self.host)),
            entity.position(&*self.host),
        ) {
            let sound = if amount > 4.0 {
                "minecraft:entity.player.big_fall"
            } else {
                "minecraft:entity.player.small_fall"
            };
            level.play_sound(self.host, sound, at, SoundSource::Players, 1.0, 1.0);
        }
        entity.hurt(self.host, "minecraft:fall", amount, None, None);
    }
}
