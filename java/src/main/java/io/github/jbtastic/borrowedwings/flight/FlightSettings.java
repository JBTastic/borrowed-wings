package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.CombatLock;
import io.github.jbtastic.borrowedwings.core.CostConfig;
import io.github.jbtastic.borrowedwings.core.FlightRules;
import io.github.jbtastic.borrowedwings.core.ResourceLimits;
import io.github.jbtastic.borrowedwings.core.ResourceMode;

/** Alle Einstellungen des Servers. In M5 kommt das aus der Config-Datei. */
public record FlightSettings(ResourceMode mode, CostConfig costs, ResourceLimits limits, FlightRules rules,
		int combatLockTicks, boolean attackLocks, int rateWindowTicks, boolean blockInWater, boolean blockInLava,
		boolean blockWhileRiding) {
	public static final FlightSettings DEFAULT = new FlightSettings(ResourceMode.XP, CostConfig.DEFAULT,
			ResourceLimits.DEFAULT, FlightRules.DEFAULT, CombatLock.DEFAULT_LOCK_TICKS, CombatLock.DEFAULT_ATTACK_LOCKS, 40,
			true, true, true);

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
