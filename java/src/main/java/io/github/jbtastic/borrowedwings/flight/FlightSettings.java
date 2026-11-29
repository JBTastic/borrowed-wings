package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.CombatLock;
import io.github.jbtastic.borrowedwings.core.CostConfig;
import io.github.jbtastic.borrowedwings.core.FlightRules;
import io.github.jbtastic.borrowedwings.core.ResourceLimits;
import io.github.jbtastic.borrowedwings.core.ResourceMode;

/** Alle Einstellungen des Servers. In M5 kommt das aus der Config-Datei. */
public record FlightSettings(ResourceMode mode, CostConfig costs, ResourceLimits limits, FlightRules rules,
		int combatLockTicks, boolean attackLocks, int rateWindowTicks) {
	public static final FlightSettings DEFAULT = new FlightSettings(ResourceMode.XP, CostConfig.DEFAULT,
			ResourceLimits.DEFAULT, FlightRules.DEFAULT, CombatLock.DEFAULT_LOCK_TICKS, CombatLock.DEFAULT_ATTACK_LOCKS, 40);
}
