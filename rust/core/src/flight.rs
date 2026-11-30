//! Flight phases of one player, advanced every tick.
//!
//! Sequence: `Idle` → (start) `Flying` → (voluntarily) `Idle`, or `Flying` → (empty/restricted)
//! `Sinking` → (after `sink_ticks` or touching the ground) `Idle` = free fall.

use super::error::{InvalidArgument, require_non_negative};

/// `Idle` = on the ground or in free fall, `Flying` = flying, `Sinking` = slow descent before
/// free fall.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum FlightPhase {
    Idle,
    Flying,
    Sinking,
}

impl FlightPhase {
    /// Java/spec name (`IDLE`, `FLYING`, `SINKING`).
    pub fn name(self) -> &'static str {
        match self {
            FlightPhase::Idle => "IDLE",
            FlightPhase::Flying => "FLYING",
            FlightPhase::Sinking => "SINKING",
        }
    }
}

/// Events the mod reacts to (message, sound, effect).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum FlightEvent {
    Started,
    Stopped,
    WarnFirst,
    WarnSecond,
    SinkingStarted,
    SinkingEnded,
}

impl FlightEvent {
    /// Java/spec name (`STARTED`, `WARN_FIRST`, ...).
    pub fn name(self) -> &'static str {
        match self {
            FlightEvent::Started => "STARTED",
            FlightEvent::Stopped => "STOPPED",
            FlightEvent::WarnFirst => "WARN_FIRST",
            FlightEvent::WarnSecond => "WARN_SECOND",
            FlightEvent::SinkingStarted => "SINKING_STARTED",
            FlightEvent::SinkingEnded => "SINKING_ENDED",
        }
    }
}

/// Rules for the flight sequence.
///
/// * `warn_first_seconds`: first warning at this remaining time
/// * `warn_second_seconds`: second warning at this remaining time (`<=` first)
/// * `sink_ticks`: duration of the sinking phase in ticks (20 ticks = 1 s)
/// * `rearm_margin`: a warning is re-armed once the remaining time rises this many seconds
///   above its threshold
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct FlightRules {
    warn_first_seconds: f64,
    warn_second_seconds: f64,
    sink_ticks: i32,
    rearm_margin: f64,
}

impl FlightRules {
    pub const DEFAULT: FlightRules = FlightRules {
        warn_first_seconds: 10.0,
        warn_second_seconds: 5.0,
        sink_ticks: 60,
        rearm_margin: 2.0,
    };

    pub fn new(
        warn_first_seconds: f64,
        warn_second_seconds: f64,
        sink_ticks: i32,
        rearm_margin: f64,
    ) -> Result<Self, InvalidArgument> {
        require_non_negative("warnFirstSeconds", warn_first_seconds)?;
        require_non_negative("warnSecondSeconds", warn_second_seconds)?;
        require_non_negative("rearmMargin", rearm_margin)?;
        if warn_second_seconds > warn_first_seconds {
            return Err(InvalidArgument::new(
                "warnSecondSeconds must be <= warnFirstSeconds",
            ));
        }
        if sink_ticks < 0 {
            return Err(InvalidArgument::new(format!(
                "sinkTicks must be >= 0: {sink_ticks}"
            )));
        }
        Ok(Self {
            warn_first_seconds,
            warn_second_seconds,
            sink_ticks,
            rearm_margin,
        })
    }

    pub fn warn_first_seconds(&self) -> f64 {
        self.warn_first_seconds
    }

    pub fn warn_second_seconds(&self) -> f64 {
        self.warn_second_seconds
    }

    pub fn sink_ticks(&self) -> i32 {
        self.sink_ticks
    }

    pub fn rearm_margin(&self) -> f64 {
        self.rearm_margin
    }
}

impl Default for FlightRules {
    fn default() -> Self {
        Self::DEFAULT
    }
}

/// State per tick.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct FlightInput {
    /// Player wants to fly (vanilla flag `abilities.flying`).
    pub flying_requested: bool,
    /// Minimum values for starting are met.
    pub can_start: bool,
    /// Resource no longer suffices.
    pub empty: bool,
    /// Estimated remaining flight time.
    pub remaining_seconds: f64,
    /// A restriction is active (water, lava, riding, combat lock).
    pub restricted: bool,
    /// Player is standing on the ground.
    pub on_ground: bool,
}

/// Result per tick.
#[derive(Debug, Clone, PartialEq)]
pub struct FlightOutput {
    pub phase: FlightPhase,
    /// Value for the vanilla flag `abilities.mayfly`.
    pub may_fly: bool,
    /// Reset the fall distance to 0 in this tick.
    pub reset_fall_distance: bool,
    pub events: Vec<FlightEvent>,
}

/// Flight state of one player.
#[derive(Debug, Clone)]
pub struct FlightSession {
    rules: FlightRules,
    phase: FlightPhase,
    sink_ticks_left: i32,
    warned_first: bool,
    warned_second: bool,
}

impl FlightSession {
    pub fn new(rules: FlightRules) -> Self {
        Self {
            rules,
            phase: FlightPhase::Idle,
            sink_ticks_left: 0,
            warned_first: false,
            warned_second: false,
        }
    }

    pub fn phase(&self) -> FlightPhase {
        self.phase
    }

    /// Advances the session by one tick.
    pub fn tick(&mut self, input: &FlightInput) -> FlightOutput {
        let mut events = Vec::with_capacity(2);
        let (may_fly, reset_fall_distance) = match self.phase {
            FlightPhase::Idle => self.idle(input, &mut events),
            FlightPhase::Flying => self.flying(input, &mut events),
            FlightPhase::Sinking => self.sinking(input, &mut events),
        };
        FlightOutput {
            phase: self.phase,
            may_fly,
            reset_fall_distance,
            events,
        }
    }

    fn may_start(input: &FlightInput) -> bool {
        input.can_start && !input.restricted && !input.empty
    }

    fn idle(&mut self, input: &FlightInput, events: &mut Vec<FlightEvent>) -> (bool, bool) {
        let may_fly = Self::may_start(input);
        if input.flying_requested && may_fly {
            self.phase = FlightPhase::Flying;
            self.warned_first = false;
            self.warned_second = false;
            events.push(FlightEvent::Started);
            self.check_warnings(input.remaining_seconds, events);
            return (true, true);
        }
        (may_fly, false)
    }

    fn flying(&mut self, input: &FlightInput, events: &mut Vec<FlightEvent>) -> (bool, bool) {
        if input.empty || input.restricted {
            self.phase = FlightPhase::Sinking;
            self.sink_ticks_left = 0.max(self.rules.sink_ticks - 1); // this tick already counts
            events.push(FlightEvent::SinkingStarted);
            return (false, true);
        }
        if !input.flying_requested {
            self.phase = FlightPhase::Idle;
            events.push(FlightEvent::Stopped);
            return (Self::may_start(input), false);
        }
        self.check_warnings(input.remaining_seconds, events);
        (true, true)
    }

    fn sinking(&mut self, input: &FlightInput, events: &mut Vec<FlightEvent>) -> (bool, bool) {
        if input.on_ground || self.sink_ticks_left <= 0 {
            self.phase = FlightPhase::Idle;
            events.push(FlightEvent::SinkingEnded);
            return (Self::may_start(input), false);
        }
        self.sink_ticks_left -= 1;
        (false, true)
    }

    fn check_warnings(&mut self, remaining: f64, events: &mut Vec<FlightEvent>) {
        let r = &self.rules;
        if self.warned_first && remaining > r.warn_first_seconds + r.rearm_margin {
            self.warned_first = false;
        }
        if self.warned_second && remaining > r.warn_second_seconds + r.rearm_margin {
            self.warned_second = false;
        }
        if remaining <= r.warn_second_seconds {
            if !self.warned_second {
                events.push(FlightEvent::WarnSecond);
                self.warned_second = true;
            }
            self.warned_first = true; // the first warning is superseded by this
        } else if remaining <= r.warn_first_seconds && !self.warned_first {
            events.push(FlightEvent::WarnFirst);
            self.warned_first = true;
        }
    }
}
