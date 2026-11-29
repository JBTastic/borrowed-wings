package io.github.jbtastic.borrowedwings.client;

import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;

/** Letzter vom Server gemeldeter Flugzustand (nur Client). */
public final class ClientFlightState {
	private static volatile FlightStatusPayload last;

	private ClientFlightState() {
	}

	public static FlightStatusPayload last() {
		return last;
	}

	static void update(FlightStatusPayload payload) {
		last = payload;
	}

	static void clear() {
		last = null;
	}
}
