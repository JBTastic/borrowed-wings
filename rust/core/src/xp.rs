//! Vanilla XP formulas (Minecraft 26.3) and the exact XP account.

use crate::error::{InvalidArgument, require_non_negative};
use crate::jmath;

/// XP points needed on `level` to reach `level + 1`.
pub fn points_for_next_level(level: i32) -> Result<i32, InvalidArgument> {
    if level < 0 {
        return Err(InvalidArgument::new(format!("level < 0: {level}")));
    }
    Ok(points_for_next_level_unchecked(level))
}

fn points_for_next_level_unchecked(level: i32) -> i32 {
    // int arithmetic wraps like in Java
    if level >= 30 {
        112i32.wrapping_add((level - 30).wrapping_mul(9))
    } else if level >= 15 {
        37 + (level - 15) * 5
    } else {
        7 + level * 2
    }
}

/// Total XP points needed for `level` (with an empty bar).
pub fn total_points_for_level(level: i32) -> Result<i64, InvalidArgument> {
    if level < 0 {
        return Err(InvalidArgument::new(format!("level < 0: {level}")));
    }
    let l = i64::from(level);
    // long arithmetic wraps like in Java
    Ok(if level <= 16 {
        l * l + 6 * l
    } else if level <= 31 {
        // 2.5 L^2 - 40.5 L + 360, computed with integers
        (5 * l * l - 81 * l + 720) / 2
    } else {
        // 4.5 L^2 - 162.5 L + 2220
        9i64.wrapping_mul(l)
            .wrapping_mul(l)
            .wrapping_sub(325 * l)
            .wrapping_add(4440)
            / 2
    })
}

/// Level for a total number of points.
pub fn level_for_total_points(total: i64) -> Result<i32, InvalidArgument> {
    if total < 0 {
        return Err(InvalidArgument::new(format!("total < 0: {total}")));
    }
    let mut level = 0i32;
    let mut reached = 0i64;
    while reached + i64::from(points_for_next_level_unchecked(level)) <= total {
        reached += i64::from(points_for_next_level_unchecked(level));
        level += 1;
    }
    Ok(level)
}

/// Points within the current level for a total number of points.
pub fn points_into_level(total: i64) -> Result<i64, InvalidArgument> {
    Ok(total - total_points_for_level(level_for_total_points(total)?)?)
}

/// Exact XP account in whole points with a fraction accumulator.
///
/// Costs are summed up; only whole points are deducted, so even tiny costs per tick are not lost.
#[derive(Debug, Clone, PartialEq)]
pub struct XpAccount {
    points: i64,
    pending: f64,
}

impl XpAccount {
    /// Tolerance against floating-point errors when summing up (10 x 0.1 should be exactly 1).
    const EPS: f64 = 1e-9;

    /// New account with `points >= 0`.
    pub fn new(points: i64) -> Result<Self, InvalidArgument> {
        if points < 0 {
            return Err(InvalidArgument::new(format!("points < 0: {points}")));
        }
        Ok(Self {
            points,
            pending: 0.0,
        })
    }

    /// Charges a cost. `Ok(true)` if it could be paid; `Ok(false)` if the account does not cover
    /// it (it is then set to 0). Errors for a negative or non-finite cost.
    pub fn charge(&mut self, cost: f64) -> Result<bool, InvalidArgument> {
        require_non_negative("cost", cost)?;
        let due = self.pending + cost;
        let whole = jmath::floor_to_long(due + Self::EPS);
        if whole > self.points || (self.points == 0 && cost > 0.0) {
            self.points = 0;
            self.pending = 0.0;
            return Ok(false);
        }
        self.points -= whole;
        self.pending = jmath::max(0.0, due - whole as f64);
        if self.pending < Self::EPS {
            self.pending = 0.0;
        }
        Ok(true)
    }

    pub fn points(&self) -> i64 {
        self.points
    }

    /// Accumulated fraction that does not yet add up to a whole point (0 <= x < 1).
    pub fn pending_fraction(&self) -> f64 {
        self.pending
    }

    /// Points minus the accumulated fraction.
    pub fn available(&self) -> f64 {
        self.points as f64 - self.pending
    }

    pub fn is_empty(&self) -> bool {
        self.points == 0
    }
}
