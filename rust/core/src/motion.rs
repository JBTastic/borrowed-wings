//! Prediction of the steady movement per tick of a flying player (spec/estimate.json, "motion").
//!
//! In flight the speed approaches its final value geometrically, `d(n+1) = f * d(n) + a`.
//! Comparing the sums of the last two blocks of `k` samples gives the final speed without knowing
//! `a`, so the remaining time is right shortly after a change of behavior.

use crate::costs::ResourceCosts;
use crate::error::{InvalidArgument, require_non_negative};
use crate::jmath;

/// Ring buffer of the last `2 * window` movements with the final-speed prediction.
#[derive(Debug, Clone)]
pub struct MotionPredictor {
    window: usize,
    horizontal: Vec<f64>,
    vertical: Vec<f64>,
    next: usize,
    count: usize,
}

impl Default for MotionPredictor {
    fn default() -> Self {
        Self::with_window(Self::DEFAULT_WINDOW).expect("default window is valid")
    }
}

impl MotionPredictor {
    pub const DEFAULT_WINDOW: usize = 10;
    pub const MIN_WINDOW: usize = 5;
    pub const HORIZONTAL_FRICTION: f64 = 0.91;
    pub const VERTICAL_FRICTION: f64 = 0.6;

    /// Predictor with the default window.
    pub fn new() -> Self {
        Self::default()
    }

    /// Predictor with a window of at least `MIN_WINDOW` samples.
    pub fn with_window(window: usize) -> Result<Self, InvalidArgument> {
        if window < Self::MIN_WINDOW {
            return Err(InvalidArgument::new(format!(
                "window must be >= {}: {window}",
                Self::MIN_WINDOW
            )));
        }
        Ok(Self {
            window,
            horizontal: vec![0.0; 2 * window],
            vertical: vec![0.0; 2 * window],
            next: 0,
            count: 0,
        })
    }

    /// Movement of one tick: horizontal distance (finite, `>= 0`) and vertical movement (finite).
    pub fn add(&mut self, horizontal_distance: f64, dy: f64) -> Result<(), InvalidArgument> {
        require_non_negative("horizontal", horizontal_distance)?;
        if !dy.is_finite() {
            return Err(InvalidArgument::new(format!(
                "dy must be finite: {}",
                jmath::double_to_string(dy)
            )));
        }
        self.horizontal[self.next] = horizontal_distance;
        self.vertical[self.next] = dy;
        self.next = (self.next + 1) % self.horizontal.len();
        self.count = (self.count + 1).min(self.horizontal.len());
        Ok(())
    }

    /// Predicted horizontal distance per tick (never below 0).
    pub fn horizontal(&self) -> f64 {
        jmath::max(
            0.0,
            self.predict(&self.horizontal, Self::HORIZONTAL_FRICTION),
        )
    }

    /// Predicted vertical movement per tick (negative = sinking).
    pub fn vertical(&self) -> f64 {
        self.predict(&self.vertical, Self::VERTICAL_FRICTION)
    }

    /// Predicted consumption per second for the given costs.
    pub fn rate_per_second(&self, costs: &ResourceCosts) -> Result<f64, InvalidArgument> {
        costs.cost(1.0, self.horizontal() * 20.0, self.vertical() * 20.0)
    }

    pub fn reset(&mut self) {
        self.next = 0;
        self.count = 0;
    }

    /// i-th sample in chronological order (0 = oldest kept).
    fn at(&self, samples: &[f64], i: usize) -> f64 {
        let len = samples.len();
        let oldest = (self.next + len - self.count) % len;
        samples[(oldest + i) % len]
    }

    fn predict(&self, samples: &[f64], friction: f64) -> f64 {
        let count = self.count;
        if count == 0 {
            return 0.0;
        }
        let k = self.window.min(count / 2);
        if k < Self::MIN_WINDOW {
            let mut sum = 0.0;
            for i in 0..count {
                sum += self.at(samples, i);
            }
            return sum / count as f64;
        }
        let mut early = 0.0;
        for i in count - 2 * k..count - k {
            early += self.at(samples, i);
        }
        let mut late = 0.0;
        for i in count - k..count {
            late += self.at(samples, i);
        }
        let mut fk = 1.0;
        for _ in 0..k {
            fk *= friction;
        }
        (late - fk * early) / (k as f64 * (1.0 - fk))
    }
}
