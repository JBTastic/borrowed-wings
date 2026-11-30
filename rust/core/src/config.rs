//! Complete mod configuration and the mutable draft for the config screen.

use crate::costs::{CostConfig, ResourceCosts};
use crate::error::{InvalidArgument, require_non_negative};
use crate::flight::FlightRules;
use crate::jmath;
use crate::resources::{ResourceLimits, ResourceMode};
use crate::uuid::Uuid;

const TICKS_PER_SECOND: f64 = 20.0;
const REARM_MARGIN_SECONDS: f64 = 2.0;

/// Complete mod configuration (server + HUD). Times in seconds, as in the config file;
/// [`ModConfig::rules`] and [`ModConfig::combat_lock_ticks`] convert to ticks.
#[derive(Debug, Clone, PartialEq)]
pub struct ModConfig {
    mode: ResourceMode,
    costs: CostConfig,
    limits: ResourceLimits,
    warn_first_seconds: f64,
    warn_second_seconds: f64,
    sink_seconds: f64,
    combat_lock_seconds: f64,
    attack_locks: bool,
    block_in_water: bool,
    block_in_lava: bool,
    block_while_riding: bool,
    banned_players: Vec<Uuid>,
    hud_enabled: bool,
}

impl Default for ModConfig {
    fn default() -> Self {
        Self {
            mode: ResourceMode::Xp,
            costs: CostConfig::DEFAULT,
            limits: ResourceLimits::DEFAULT,
            warn_first_seconds: 10.0,
            warn_second_seconds: 5.0,
            sink_seconds: 3.0,
            combat_lock_seconds: 5.0,
            attack_locks: false,
            block_in_water: true,
            block_in_lava: true,
            block_while_riding: true,
            banned_players: Vec::new(),
            hud_enabled: true,
        }
    }
}

/// Seconds to ticks like Java's `(int) Math.round(seconds * 20)` (the cast truncates bits).
fn to_ticks(seconds: f64) -> Result<i32, InvalidArgument> {
    require_non_negative("seconds", seconds)?;
    Ok(jmath::round(seconds * TICKS_PER_SECOND) as i32)
}

impl ModConfig {
    /// Validates warning thresholds, sink duration and combat lock duration.
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        mode: ResourceMode,
        costs: CostConfig,
        limits: ResourceLimits,
        warn_first_seconds: f64,
        warn_second_seconds: f64,
        sink_seconds: f64,
        combat_lock_seconds: f64,
        attack_locks: bool,
        block_in_water: bool,
        block_in_lava: bool,
        block_while_riding: bool,
        banned_players: Vec<Uuid>,
        hud_enabled: bool,
    ) -> Result<Self, InvalidArgument> {
        FlightRules::new(
            warn_first_seconds,
            warn_second_seconds,
            to_ticks(sink_seconds)?,
            REARM_MARGIN_SECONDS,
        )?;
        require_non_negative("combatLockSeconds", combat_lock_seconds)?;
        Ok(Self {
            mode,
            costs,
            limits,
            warn_first_seconds,
            warn_second_seconds,
            sink_seconds,
            combat_lock_seconds,
            attack_locks,
            block_in_water,
            block_in_lava,
            block_while_riding,
            banned_players,
            hud_enabled,
        })
    }

    pub fn mode(&self) -> ResourceMode {
        self.mode
    }

    pub fn costs(&self) -> &CostConfig {
        &self.costs
    }

    pub fn limits(&self) -> &ResourceLimits {
        &self.limits
    }

    pub fn warn_first_seconds(&self) -> f64 {
        self.warn_first_seconds
    }

    pub fn warn_second_seconds(&self) -> f64 {
        self.warn_second_seconds
    }

    pub fn sink_seconds(&self) -> f64 {
        self.sink_seconds
    }

    pub fn combat_lock_seconds(&self) -> f64 {
        self.combat_lock_seconds
    }

    pub fn attack_locks(&self) -> bool {
        self.attack_locks
    }

    pub fn block_in_water(&self) -> bool {
        self.block_in_water
    }

    pub fn block_in_lava(&self) -> bool {
        self.block_in_lava
    }

    pub fn block_while_riding(&self) -> bool {
        self.block_while_riding
    }

    pub fn banned_players(&self) -> &[Uuid] {
        &self.banned_players
    }

    pub fn hud_enabled(&self) -> bool {
        self.hud_enabled
    }

    /// Flight rules in ticks.
    pub fn rules(&self) -> FlightRules {
        FlightRules::new(
            self.warn_first_seconds,
            self.warn_second_seconds,
            self.sink_ticks(),
            REARM_MARGIN_SECONDS,
        )
        .expect("validated in ModConfig::new")
    }

    fn sink_ticks(&self) -> i32 {
        to_ticks(self.sink_seconds).expect("validated in ModConfig::new")
    }

    /// Combat lock duration in ticks.
    pub fn combat_lock_ticks(&self) -> i32 {
        to_ticks(self.combat_lock_seconds).expect("validated in ModConfig::new")
    }
}

/// Mutable draft of a [`ModConfig`] for the config screen; validated by [`ConfigDraft::to_config`].
#[derive(Debug, Clone, PartialEq)]
pub struct ConfigDraft {
    pub mode: ResourceMode,
    pub xp_per_second: f64,
    pub xp_per_block_horizontal: f64,
    pub xp_per_block_up: f64,
    pub hunger_per_second: f64,
    pub hunger_per_block_horizontal: f64,
    pub hunger_per_block_up: f64,
    pub min_start_xp_points: i64,
    pub min_start_food: i32,
    pub food_floor: i32,
    pub warn_first_seconds: f64,
    pub warn_second_seconds: f64,
    pub sink_seconds: f64,
    pub combat_lock_seconds: f64,
    pub attack_locks: bool,
    pub block_in_water: bool,
    pub block_in_lava: bool,
    pub block_while_riding: bool,
    pub hud_enabled: bool,
    banned_players: Vec<Uuid>,
}

impl ConfigDraft {
    pub fn of(c: &ModConfig) -> Self {
        Self {
            mode: c.mode,
            xp_per_second: c.costs.xp.per_second(),
            xp_per_block_horizontal: c.costs.xp.per_block_horizontal(),
            xp_per_block_up: c.costs.xp.per_block_up(),
            hunger_per_second: c.costs.hunger.per_second(),
            hunger_per_block_horizontal: c.costs.hunger.per_block_horizontal(),
            hunger_per_block_up: c.costs.hunger.per_block_up(),
            min_start_xp_points: c.limits.min_start_xp_points(),
            min_start_food: c.limits.min_start_food(),
            food_floor: c.limits.food_floor(),
            warn_first_seconds: c.warn_first_seconds,
            warn_second_seconds: c.warn_second_seconds,
            sink_seconds: c.sink_seconds,
            combat_lock_seconds: c.combat_lock_seconds,
            attack_locks: c.attack_locks,
            block_in_water: c.block_in_water,
            block_in_lava: c.block_in_lava,
            block_while_riding: c.block_while_riding,
            hud_enabled: c.hud_enabled,
            banned_players: c.banned_players.clone(),
        }
    }

    /// Builds the config; errors with a readable message if values are invalid.
    pub fn to_config(&self) -> Result<ModConfig, InvalidArgument> {
        let costs = CostConfig {
            xp: ResourceCosts::new(
                self.xp_per_second,
                self.xp_per_block_horizontal,
                self.xp_per_block_up,
            )?,
            hunger: ResourceCosts::new(
                self.hunger_per_second,
                self.hunger_per_block_horizontal,
                self.hunger_per_block_up,
            )?,
        };
        let limits = ResourceLimits::new(
            self.min_start_xp_points,
            self.min_start_food,
            self.food_floor,
        )?;
        ModConfig::new(
            self.mode,
            costs,
            limits,
            self.warn_first_seconds,
            self.warn_second_seconds,
            self.sink_seconds,
            self.combat_lock_seconds,
            self.attack_locks,
            self.block_in_water,
            self.block_in_lava,
            self.block_while_riding,
            self.banned_players.clone(),
            self.hud_enabled,
        )
    }
}
