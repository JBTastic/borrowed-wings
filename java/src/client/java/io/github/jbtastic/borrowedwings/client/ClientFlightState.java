package io.github.jbtastic.borrowedwings.client;

import io.github.jbtastic.borrowedwings.core.CountdownSmoother;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;

/** Letzter vom Server gemeldeter Flugzustand plus geglaetteter Countdown (nur Client). */
public final class ClientFlightState {
	private static final double SECONDS_PER_TICK = 0.05;
	private static final CountdownSmoother SMOOTHER = new CountdownSmoother();
	private static volatile FlightStatusPayload last;

	private ClientFlightState() {
	}

	public static FlightStatusPayload last() {
		return last;
	}

	/** Geglaettete Restzeit fuer die Anzeige. */
	public static double displaySeconds() {
		return SMOOTHER.display();
	}

	static void update(FlightStatusPayload payload) {
		last = payload;
		if (payload.phase() == FlightPhase.FLYING) {
			SMOOTHER.target(payload.remainingSeconds());
		} else {
			SMOOTHER.reset();
		}
	}

	/** Jeden Client-Tick (nicht im Pausenmenue). */
	static void tick() {
		FlightStatusPayload s = last;
		if (s != null && s.phase() == FlightPhase.FLYING) {
			SMOOTHER.tick(SECONDS_PER_TICK);
		}
	}

	static void clear() {
		last = null;
		SMOOTHER.reset();
	}
}
