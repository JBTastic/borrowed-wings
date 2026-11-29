package io.github.jbtastic.borrowedwings.core;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Komplette Mod-Konfiguration (Server + HUD). Zeiten in Sekunden, wie in der Config-Datei;
 * {@link #rules()} und {@link #combatLockTicks()} rechnen in Ticks um.
 */
public record ModConfig(ResourceMode mode, CostConfig costs, ResourceLimits limits, double warnFirstSeconds,
		double warnSecondSeconds, double sinkSeconds, double combatLockSeconds, boolean attackLocks,
		boolean blockInWater, boolean blockInLava, boolean blockWhileRiding, List<UUID> bannedPlayers,
		boolean hudEnabled) {
	private static final int TICKS_PER_SECOND = 20;
	private static final double REARM_MARGIN_SECONDS = 2.0;

	public static final ModConfig DEFAULT = new ModConfig(ResourceMode.XP, CostConfig.DEFAULT, ResourceLimits.DEFAULT,
			10.0, 5.0, 3.0, 5.0, false, true, true, true, List.of(), true);

	public ModConfig {
		Objects.requireNonNull(mode, "mode");
		Objects.requireNonNull(costs, "costs");
		Objects.requireNonNull(limits, "limits");
		bannedPlayers = List.copyOf(bannedPlayers);
		// prueft Warnschwellen und Sinkdauer
		new FlightRules(warnFirstSeconds, warnSecondSeconds, toTicks(sinkSeconds), REARM_MARGIN_SECONDS);
		ResourceCosts.requireNonNegative("combatLockSeconds", combatLockSeconds);
	}

	private static int toTicks(double seconds) {
		ResourceCosts.requireNonNegative("seconds", seconds);
		return (int) Math.round(seconds * TICKS_PER_SECOND);
	}

	public FlightRules rules() {
		return new FlightRules(warnFirstSeconds, warnSecondSeconds, toTicks(sinkSeconds), REARM_MARGIN_SECONDS);
	}

	public int combatLockTicks() {
		return toTicks(combatLockSeconds);
	}
}
