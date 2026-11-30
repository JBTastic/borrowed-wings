package de.jbtastic.borrowedwings.flight;

import de.jbtastic.borrowedwings.core.CombatLock;
import de.jbtastic.borrowedwings.core.FlightPhase;
import de.jbtastic.borrowedwings.core.FlightSession;
import de.jbtastic.borrowedwings.core.MotionPredictor;
import de.jbtastic.borrowedwings.core.XpAccount;
import net.minecraft.world.phys.Vec3;

/** Runtime state of a player (not saved; created anew on login). */
final class PlayerFlight {
	final FlightSettings settings;
	final FlightSession session;
	final CombatLock combat;
	final MotionPredictor motion = new MotionPredictor();
	XpAccount account;
	Vec3 lastPosition;
	boolean sinkEffectApplied;
	FlightPhase lastSentPhase;
	/** Ticks since the flight started; the first ticks (double jump, climbing) are not measured. */
	int flightTicks;

	PlayerFlight(FlightSettings settings) {
		this.settings = settings;
		session = new FlightSession(settings.rules());
		combat = new CombatLock(settings.combatLockTicks(), settings.attackLocks());
	}
}
