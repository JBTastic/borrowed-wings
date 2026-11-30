package io.github.jbtastic.borrowedwings.core;

/**
 * Combat lock: after damage from a living entity (and optionally after attacking one
 * yourself) flight is locked for {@code lockTicks} ticks. Environmental damage is not reported.
 */
public final class CombatLock {
	public static final int DEFAULT_LOCK_TICKS = 100;
	public static final boolean DEFAULT_ATTACK_LOCKS = false;

	private static final long NEVER = Long.MIN_VALUE;

	private final int lockTicks;
	private final boolean attackLocks;
	private long lastLockTick = NEVER;

	public CombatLock(int lockTicks, boolean attackLocks) {
		if (lockTicks < 0) {
			throw new IllegalArgumentException("lockTicks must be >= 0: " + lockTicks);
		}
		this.lockTicks = lockTicks;
		this.attackLocks = attackLocks;
	}

	public void onDamagedByEntity(long tick) {
		lastLockTick = Math.max(lastLockTick, tick);
	}

	public void onAttack(long tick) {
		if (attackLocks) {
			lastLockTick = Math.max(lastLockTick, tick);
		}
	}

	public boolean isLocked(long tick) {
		return lockTicks > 0 && lastLockTick != NEVER && tick >= lastLockTick && tick - lastLockTick < lockTicks;
	}
}
