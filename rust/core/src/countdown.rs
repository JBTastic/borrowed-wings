//! Smoothed countdown for the HUD display (spec/countdown.json).
//!
//! The display and the last server estimate both count down in real time; on every tick the
//! display moves towards the estimate by a fraction of the error beyond a dead zone. Small noise
//! is ignored, the display never jumps up, and large drops are applied at once.

use crate::jmath;

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct CountdownSmoother {
    display: f64,
    target: f64,
}

impl Default for CountdownSmoother {
    fn default() -> Self {
        Self::new()
    }
}

impl CountdownSmoother {
    const DEAD_ZONE: f64 = 1.0;
    const SNAP_ABSOLUTE: f64 = 3.0;
    const SNAP_RELATIVE: f64 = 0.10;
    const CORRECTION_PER_SECOND: f64 = 3.0;

    /// Smoother without a value yet (display is NaN).
    pub fn new() -> Self {
        Self {
            display: f64::NAN,
            target: f64::NAN,
        }
    }

    pub fn dead_zone(&self) -> f64 {
        Self::DEAD_ZONE
    }

    pub fn snap_absolute(&self) -> f64 {
        Self::SNAP_ABSOLUTE
    }

    pub fn snap_relative(&self) -> f64 {
        Self::SNAP_RELATIVE
    }

    pub fn correction_per_second(&self) -> f64 {
        Self::CORRECTION_PER_SECOND
    }

    /// New estimate from the server.
    pub fn target(&mut self, seconds: f64) {
        if !self.display.is_finite() || !seconds.is_finite() {
            self.display = seconds;
            self.target = seconds;
            return;
        }
        self.target = seconds;
        if self.display - seconds > jmath::max(Self::SNAP_ABSOLUTE, Self::SNAP_RELATIVE * seconds) {
            self.display = seconds;
        }
    }

    /// Real time passes.
    pub fn tick(&mut self, dt_seconds: f64) {
        if !self.display.is_finite() {
            return;
        }
        self.display = jmath::max(0.0, self.display - dt_seconds);
        self.target = jmath::max(0.0, self.target - dt_seconds);
        let error = self.target - self.display;
        if error.abs() > Self::DEAD_ZONE {
            self.display += (error - jmath::copy_sign(Self::DEAD_ZONE, error))
                * Self::CORRECTION_PER_SECOND
                * dt_seconds;
            self.display = jmath::max(0.0, self.display);
        }
    }

    pub fn display(&self) -> f64 {
        self.display
    }

    pub fn reset(&mut self) {
        self.display = f64::NAN;
        self.target = f64::NAN;
    }
}
