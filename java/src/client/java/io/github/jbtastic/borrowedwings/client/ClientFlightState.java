package io.github.jbtastic.borrowedwings.client;

import io.github.jbtastic.borrowedwings.core.CountdownSmoother;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;

/** Last flight state reported by the server plus the smoothed countdown (client only). */
public final class ClientFlightState {
	private static final double SECONDS_PER_TICK = 0.05;
	private static final CountdownSmoother SMOOTHER = new CountdownSmoother();
	private static volatile FlightStatusPayload last;

	private ClientFlightState() {
	}

	public static FlightStatusPayload last() {
		return last;
	}

	/** Smoothed remaining time for the display. */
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

	/** Every client tick (not while in the pause menu). */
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
