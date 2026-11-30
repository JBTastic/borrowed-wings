//! Remaining flight time calculation.

use super::jmath;
use super::resources::ResourceMode;

/// Vanilla: 4.0 exhaustion = 1 saturation or hunger point.
const EXHAUSTION_PER_POINT: f64 = 4.0;

/// Exhaustion that can still be used up before reaching the floor.
pub fn hunger_available(food: i32, saturation: f32, exhaustion: f32, floor: i32) -> f64 {
    if food <= floor {
        return 0.0;
    }
    let available = EXHAUSTION_PER_POINT
        * (f64::from(saturation) + f64::from(food) - f64::from(floor))
        - f64::from(exhaustion);
    jmath::max(0.0, available)
}

/// Estimated remaining flight time in seconds.
pub fn seconds(
    mode: ResourceMode,
    xp_available: f64,
    hunger_available: f64,
    xp_rate: f64,
    hunger_rate: f64,
) -> f64 {
    let xp = time(xp_available, xp_rate);
    let hunger = time(hunger_available, hunger_rate);
    match mode {
        ResourceMode::Xp => xp,
        ResourceMode::Hunger => hunger,
        ResourceMode::XpThenHunger | ResourceMode::HungerThenXp => xp + hunger,
        ResourceMode::Both => jmath::min(xp, hunger),
    }
}

fn time(available: f64, rate_per_second: f64) -> f64 {
    if available <= 0.0 {
        return 0.0;
    }
    if rate_per_second <= 0.0 {
        return f64::INFINITY;
    }
    available / rate_per_second
}
