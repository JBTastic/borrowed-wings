package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.CombatLock;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.core.FlightSession;
import io.github.jbtastic.borrowedwings.core.RateEstimator;
import io.github.jbtastic.borrowedwings.core.XpAccount;
import net.minecraft.world.phys.Vec3;

/** Laufzeit-Zustand eines Spielers (nicht gespeichert; wird beim Einloggen neu angelegt). */
final class PlayerFlight {
	final FlightSettings settings;
	final FlightSession session;
	final CombatLock combat;
	final RateEstimator xpRate;
	final RateEstimator hungerRate;
	XpAccount account;
	Vec3 lastPosition;
	boolean sinkEffectApplied;
	FlightPhase lastSentPhase;
	/** Ticks seit Flugstart; die ersten Ticks (Doppelsprung, Steigen) zaehlen nicht in die Messung. */
	int flightTicks;

	PlayerFlight(FlightSettings settings) {
		this.settings = settings;
		session = new FlightSession(settings.rules());
		combat = new CombatLock(settings.combatLockTicks(), settings.attackLocks());
		xpRate = new RateEstimator(settings.rateWindowTicks());
		hungerRate = new RateEstimator(settings.rateWindowTicks());
	}
}
