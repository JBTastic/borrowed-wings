package io.github.jbtastic.borrowedwings.core;

/**
 * Flugsperre nach Kampf: nach Schaden durch ein Lebewesen (und optional nach eigenem
 * Angriff) ist der Flug {@code lockTicks} Ticks lang gesperrt. Umweltschaden wird nicht gemeldet.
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
			throw new IllegalArgumentException("lockTicks muss >= 0 sein: " + lockTicks);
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
