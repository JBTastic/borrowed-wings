package de.jbtastic.borrowedwings.flight;

import de.jbtastic.borrowedwings.core.CombatLock;
import de.jbtastic.borrowedwings.core.CostConfig;
import de.jbtastic.borrowedwings.core.FlightRules;
import de.jbtastic.borrowedwings.core.ModConfig;
import de.jbtastic.borrowedwings.core.ResourceLimits;
import de.jbtastic.borrowedwings.core.ResourceMode;

/** Settings that control a player's flight (derived from {@link ModConfig}). */
public record FlightSettings(ResourceMode mode, CostConfig costs, ResourceLimits limits, FlightRules rules,
		int combatLockTicks, boolean attackLocks, boolean blockInWater, boolean blockInLava,
		boolean blockWhileRiding) {
	public static final FlightSettings DEFAULT = new FlightSettings(ResourceMode.XP, CostConfig.DEFAULT,
			ResourceLimits.DEFAULT, FlightRules.DEFAULT, CombatLock.DEFAULT_LOCK_TICKS, CombatLock.DEFAULT_ATTACK_LOCKS,
			true, true, true);

	public static FlightSettings from(ModConfig c) {
		return new FlightSettings(c.mode(), c.costs(), c.limits(), c.rules(), c.combatLockTicks(), c.attackLocks(),
				c.blockInWater(), c.blockInLava(), c.blockWhileRiding());
	}

	public FlightSettings withMode(ResourceMode newMode) {
		return new FlightSettings(newMode, costs, limits, rules, combatLockTicks, attackLocks,
				blockInWater, blockInLava, blockWhileRiding);
	}

	public FlightSettings withAttackLocks(boolean value) {
		return new FlightSettings(mode, costs, limits, rules, combatLockTicks, value, blockInWater,
				blockInLava, blockWhileRiding);
	}

	public FlightSettings withBlockInWater(boolean value) {
		return new FlightSettings(mode, costs, limits, rules, combatLockTicks, attackLocks, value,
				blockInLava, blockWhileRiding);
	}
}
