//! Resource modes, limits, and which resource is charged.

use std::fmt;
use std::str::FromStr;

use super::error::InvalidArgument;

/// What the flight is paid with.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum ResourceMode {
    Xp,
    Hunger,
    XpThenHunger,
    HungerThenXp,
    Both,
}

impl ResourceMode {
    pub const ALL: [ResourceMode; 5] = [
        ResourceMode::Xp,
        ResourceMode::Hunger,
        ResourceMode::XpThenHunger,
        ResourceMode::HungerThenXp,
        ResourceMode::Both,
    ];

    /// Name as used in the config file and in Java (`XP_THEN_HUNGER`, ...).
    pub fn name(self) -> &'static str {
        match self {
            ResourceMode::Xp => "XP",
            ResourceMode::Hunger => "HUNGER",
            ResourceMode::XpThenHunger => "XP_THEN_HUNGER",
            ResourceMode::HungerThenXp => "HUNGER_THEN_XP",
            ResourceMode::Both => "BOTH",
        }
    }
}

impl fmt::Display for ResourceMode {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(self.name())
    }
}

impl FromStr for ResourceMode {
    type Err = InvalidArgument;

    /// Exact, case-sensitive name (like Java's `valueOf`).
    fn from_str(s: &str) -> Result<Self, Self::Err> {
        Self::ALL
            .into_iter()
            .find(|m| m.name() == s)
            .ok_or_else(|| InvalidArgument::new(format!("unknown resource mode: {s}")))
    }
}

/// What is charged in this step; `empty` = the flight cannot be paid for.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Charge {
    pub xp: f64,
    pub hunger: f64,
    pub empty: bool,
}

impl Charge {
    const EMPTY: Charge = Charge {
        xp: 0.0,
        hunger: 0.0,
        empty: true,
    };
}

/// Minimum values for starting and the floor for hunger.
///
/// * `min_start_xp_points`: minimum XP points needed to start (`>= 1`)
/// * `min_start_food`: food level needed to start (`..=20`, above `food_floor`)
/// * `food_floor`: at this food level or below, hunger counts as empty (`0..=20`)
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ResourceLimits {
    min_start_xp_points: i64,
    min_start_food: i32,
    food_floor: i32,
}

impl ResourceLimits {
    pub const MAX_FOOD: i32 = 20;

    /// 7 points = 1 level; food 8 to start; at 6 or below you cannot sprint in vanilla either.
    pub const DEFAULT: ResourceLimits = ResourceLimits {
        min_start_xp_points: 7,
        min_start_food: 8,
        food_floor: 6,
    };

    pub fn new(
        min_start_xp_points: i64,
        min_start_food: i32,
        food_floor: i32,
    ) -> Result<Self, InvalidArgument> {
        if min_start_xp_points < 1 {
            return Err(InvalidArgument::new(format!(
                "minStartXpPoints must be >= 1: {min_start_xp_points}"
            )));
        }
        if !(0..=Self::MAX_FOOD).contains(&food_floor) {
            return Err(InvalidArgument::new(format!(
                "foodFloor must be 0..20: {food_floor}"
            )));
        }
        if min_start_food > Self::MAX_FOOD || min_start_food <= food_floor {
            return Err(InvalidArgument::new(format!(
                "minStartFood must be above foodFloor and <= 20: {min_start_food} (foodFloor {food_floor})"
            )));
        }
        Ok(Self {
            min_start_xp_points,
            min_start_food,
            food_floor,
        })
    }

    pub fn min_start_xp_points(&self) -> i64 {
        self.min_start_xp_points
    }

    pub fn min_start_food(&self) -> i32 {
        self.min_start_food
    }

    pub fn food_floor(&self) -> i32 {
        self.food_floor
    }

    fn xp_available(&self, xp_points: i64) -> bool {
        xp_points > 0
    }

    fn hunger_available(&self, food_level: i32) -> bool {
        food_level > self.food_floor
    }
}

impl Default for ResourceLimits {
    fn default() -> Self {
        Self::DEFAULT
    }
}

/// What is charged in this step.
pub fn plan(
    mode: ResourceMode,
    xp_points: i64,
    food_level: i32,
    limits: &ResourceLimits,
    xp_cost: f64,
    hunger_cost: f64,
) -> Charge {
    let xp = limits.xp_available(xp_points);
    let hunger = limits.hunger_available(food_level);
    let xp_only = Charge {
        xp: xp_cost,
        hunger: 0.0,
        empty: false,
    };
    let hunger_only = Charge {
        xp: 0.0,
        hunger: hunger_cost,
        empty: false,
    };
    match mode {
        ResourceMode::Xp if xp => xp_only,
        ResourceMode::Hunger if hunger => hunger_only,
        ResourceMode::XpThenHunger if xp => xp_only,
        ResourceMode::XpThenHunger if hunger => hunger_only,
        ResourceMode::HungerThenXp if hunger => hunger_only,
        ResourceMode::HungerThenXp if xp => xp_only,
        ResourceMode::Both if xp && hunger => Charge {
            xp: xp_cost,
            hunger: hunger_cost,
            empty: false,
        },
        _ => Charge::EMPTY,
    }
}

/// May a flight be started?
pub fn can_start(
    mode: ResourceMode,
    xp_points: i64,
    food_level: i32,
    limits: &ResourceLimits,
) -> bool {
    let xp = xp_points >= limits.min_start_xp_points;
    let hunger = food_level >= limits.min_start_food;
    match mode {
        ResourceMode::Xp => xp,
        ResourceMode::Hunger => hunger,
        ResourceMode::XpThenHunger | ResourceMode::HungerThenXp => xp || hunger,
        ResourceMode::Both => xp && hunger,
    }
}
