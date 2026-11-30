//! Text and warning level for the HUD display.

use std::fmt;
use std::str::FromStr;

use crate::error::InvalidArgument;
use crate::flight::FlightRules;
use crate::jmath;

/// Warning level of the remaining time.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum Level {
    Normal,
    Warn,
    Critical,
}

impl Level {
    /// Java/spec name (`NORMAL`, `WARN`, `CRITICAL`).
    pub fn name(self) -> &'static str {
        match self {
            Level::Normal => "NORMAL",
            Level::Warn => "WARN",
            Level::Critical => "CRITICAL",
        }
    }
}

impl fmt::Display for Level {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(self.name())
    }
}

impl FromStr for Level {
    type Err = InvalidArgument;

    fn from_str(s: &str) -> Result<Self, Self::Err> {
        [Level::Normal, Level::Warn, Level::Critical]
            .into_iter()
            .find(|l| l.name() == s)
            .ok_or_else(|| InvalidArgument::new(format!("unknown level: {s}")))
    }
}

/// Remaining time as `m:ss` or `h:mm:ss`, rounded up to whole seconds; `∞` and `?` for
/// infinite and NaN.
pub fn format(seconds: f64) -> String {
    if seconds.is_nan() {
        return "?".to_owned();
    }
    if seconds.is_infinite() && seconds > 0.0 {
        return "∞".to_owned();
    }
    let total = if seconds <= 0.0 {
        0
    } else {
        jmath::ceil_to_long(seconds)
    };
    let h = total / 3600;
    let m = (total % 3600) / 60;
    let s = total % 60;
    if h > 0 {
        format!("{h}:{m:02}:{s:02}")
    } else {
        format!("{m}:{s:02}")
    }
}

/// `Critical` at or below the second warning threshold, `Warn` at or below the first.
pub fn level(seconds: f64, rules: &FlightRules) -> Level {
    if seconds <= rules.warn_second_seconds() {
        Level::Critical
    } else if seconds <= rules.warn_first_seconds() {
        Level::Warn
    } else {
        Level::Normal
    }
}
