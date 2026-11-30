//! Combat lock.

use crate::error::InvalidArgument;

/// After damage from a living entity (and optionally after attacking one yourself) flight is
/// locked for `lock_ticks` ticks; the tick of the hit counts. Environmental damage is not reported.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CombatLock {
    lock_ticks: i32,
    attack_locks: bool,
    last_lock_tick: Option<i64>,
}

impl CombatLock {
    pub const DEFAULT_LOCK_TICKS: i32 = 100;
    pub const DEFAULT_ATTACK_LOCKS: bool = false;

    pub fn new(lock_ticks: i32, attack_locks: bool) -> Result<Self, InvalidArgument> {
        if lock_ticks < 0 {
            return Err(InvalidArgument::new(format!(
                "lockTicks must be >= 0: {lock_ticks}"
            )));
        }
        Ok(Self {
            lock_ticks,
            attack_locks,
            last_lock_tick: None,
        })
    }

    pub fn on_damaged_by_entity(&mut self, tick: i64) {
        self.lock_at(tick);
    }

    pub fn on_attack(&mut self, tick: i64) {
        if self.attack_locks {
            self.lock_at(tick);
        }
    }

    fn lock_at(&mut self, tick: i64) {
        self.last_lock_tick = Some(self.last_lock_tick.map_or(tick, |last| last.max(tick)));
    }

    pub fn is_locked(&self, tick: i64) -> bool {
        match self.last_lock_tick {
            // the subtraction wraps like Java's long arithmetic
            Some(last) => {
                self.lock_ticks > 0
                    && tick >= last
                    && tick.wrapping_sub(last) < i64::from(self.lock_ticks)
            }
            None => false,
        }
    }
}
