//! Resource costs and the cost calculation per time step.

use super::error::{InvalidArgument, require_non_negative};
use super::jmath;

/// Costs of one resource: per second (also while hovering), per block horizontally, per block
/// upwards. All values are finite and `>= 0`.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct ResourceCosts {
    per_second: f64,
    per_block_horizontal: f64,
    per_block_up: f64,
}

impl ResourceCosts {
    pub fn new(
        per_second: f64,
        per_block_horizontal: f64,
        per_block_up: f64,
    ) -> Result<Self, InvalidArgument> {
        require_non_negative("perSecond", per_second)?;
        require_non_negative("perBlockHorizontal", per_block_horizontal)?;
        require_non_negative("perBlockUp", per_block_up)?;
        Ok(Self {
            per_second,
            per_block_horizontal,
            per_block_up,
        })
    }

    pub fn per_second(&self) -> f64 {
        self.per_second
    }

    pub fn per_block_horizontal(&self) -> f64 {
        self.per_block_horizontal
    }

    pub fn per_block_up(&self) -> f64 {
        self.per_block_up
    }

    /// Cost for one time step.
    ///
    /// `seconds` (1 tick = 0.05 s) and `horizontal` (blocks) must be finite and `>= 0`; `dy` must
    /// be finite, and only climbing (`dy > 0`) costs extra.
    pub fn cost(&self, seconds: f64, horizontal: f64, dy: f64) -> Result<f64, InvalidArgument> {
        require_non_negative("seconds", seconds)?;
        require_non_negative("horizontal", horizontal)?;
        if !dy.is_finite() {
            return Err(InvalidArgument::new(format!(
                "dy must be finite: {}",
                jmath::double_to_string(dy)
            )));
        }
        Ok(self.per_second * seconds
            + self.per_block_horizontal * horizontal
            + self.per_block_up * jmath::max(0.0, dy))
    }
}

/// Costs for XP (in points) and hunger (as exhaustion).
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct CostConfig {
    pub xp: ResourceCosts,
    pub hunger: ResourceCosts,
}

impl CostConfig {
    /// Default values, derived in CONTRIBUTING.md ("Design notes").
    pub const DEFAULT: CostConfig = CostConfig {
        xp: ResourceCosts {
            per_second: 1.5,
            per_block_horizontal: 0.15,
            per_block_up: 0.25,
        },
        hunger: ResourceCosts {
            per_second: 0.3,
            per_block_horizontal: 0.1,
            per_block_up: 0.15,
        },
    };
}

impl Default for CostConfig {
    fn default() -> Self {
        Self::DEFAULT
    }
}
