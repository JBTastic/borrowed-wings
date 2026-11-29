package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.CombatLock;
import io.github.jbtastic.borrowedwings.core.CostConfig;
import io.github.jbtastic.borrowedwings.core.FlightRules;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceLimits;
import io.github.jbtastic.borrowedwings.core.ResourceMode;

/** Einstellungen, mit denen ein Spieler-Flug gesteuert wird (aus {@link ModConfig} abgeleitet). */
public record FlightSettings(ResourceMode mode, CostConfig costs, ResourceLimits limits, FlightRules rules,
		int combatLockTicks, boolean attackLocks, int rateWindowTicks, boolean blockInWater, boolean blockInLava,
		boolean blockWhileRiding) {
	public static final FlightSettings DEFAULT = new FlightSettings(ResourceMode.XP, CostConfig.DEFAULT,
			ResourceLimits.DEFAULT, FlightRules.DEFAULT, CombatLock.DEFAULT_LOCK_TICKS, CombatLock.DEFAULT_ATTACK_LOCKS, 40,
			true, true, true);

	public static FlightSettings from(ModConfig c) {
		return new FlightSettings(c.mode(), c.costs(), c.limits(), c.rules(), c.combatLockTicks(), c.attackLocks(),
				DEFAULT.rateWindowTicks(), c.blockInWater(), c.blockInLava(), c.blockWhileRiding());
	}

	public FlightSettings withMode(ResourceMode newMode) {
		return new FlightSettings(newMode, costs, limits, rules, combatLockTicks, attackLocks, rateWindowTicks,
				blockInWater, blockInLava, blockWhileRiding);
	}

	public FlightSettings withAttackLocks(boolean value) {
		return new FlightSettings(mode, costs, limits, rules, combatLockTicks, value, rateWindowTicks, blockInWater,
				blockInLava, blockWhileRiding);
	}

	public FlightSettings withBlockInWater(boolean value) {
		return new FlightSettings(mode, costs, limits, rules, combatLockTicks, attackLocks, rateWindowTicks, value,
				blockInLava, blockWhileRiding);
	}
}
