package io.github.jbtastic.borrowedwings.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Flugzustand eines Spielers, wird jeden Tick weitergeschaltet.
 *
 * <p>Ablauf: IDLE → (Start) FLYING → (freiwillig) IDLE, oder FLYING → (leer/eingeschraenkt)
 * SINKING → (nach {@code sinkTicks} oder Bodenkontakt) IDLE = freier Fall.
 */
public final class FlightSession {
	private final FlightRules rules;
	private FlightPhase phase = FlightPhase.IDLE;
	private int sinkTicksLeft;
	private boolean warnedFirst;
	private boolean warnedSecond;

	public FlightSession(FlightRules rules) {
		this.rules = Objects.requireNonNull(rules, "rules");
	}

	public FlightPhase phase() {
		return phase;
	}

	public FlightOutput tick(FlightInput in) {
		List<FlightEvent> events = new ArrayList<>(2);
		return switch (phase) {
			case IDLE -> idle(in, events);
			case FLYING -> flying(in, events);
			case SINKING -> sinking(in, events);
		};
	}

	private static boolean mayStart(FlightInput in) {
		return in.canStart() && !in.restricted() && !in.empty();
	}

	private FlightOutput idle(FlightInput in, List<FlightEvent> events) {
		boolean mayFly = mayStart(in);
		if (in.flyingRequested() && mayFly) {
			phase = FlightPhase.FLYING;
			warnedFirst = false;
			warnedSecond = false;
			events.add(FlightEvent.STARTED);
			checkWarnings(in.remainingSeconds(), events);
			return new FlightOutput(phase, true, true, events);
		}
		return new FlightOutput(phase, mayFly, false, events);
	}

	private FlightOutput flying(FlightInput in, List<FlightEvent> events) {
		if (in.empty() || in.restricted()) {
			phase = FlightPhase.SINKING;
			sinkTicksLeft = Math.max(0, rules.sinkTicks() - 1); // dieser Tick zaehlt schon mit
			events.add(FlightEvent.SINKING_STARTED);
			return new FlightOutput(phase, false, true, events);
		}
		if (!in.flyingRequested()) {
			phase = FlightPhase.IDLE;
			events.add(FlightEvent.STOPPED);
			return new FlightOutput(phase, mayStart(in), false, events);
		}
		checkWarnings(in.remainingSeconds(), events);
		return new FlightOutput(phase, true, true, events);
	}

	private FlightOutput sinking(FlightInput in, List<FlightEvent> events) {
		if (in.onGround() || sinkTicksLeft <= 0) {
			phase = FlightPhase.IDLE;
			events.add(FlightEvent.SINKING_ENDED);
			return new FlightOutput(phase, mayStart(in), false, events);
		}
		sinkTicksLeft--;
		return new FlightOutput(phase, false, true, events);
	}

	private void checkWarnings(double remaining, List<FlightEvent> events) {
		if (warnedFirst && remaining > rules.warnFirstSeconds() + rules.rearmMargin()) {
			warnedFirst = false;
		}
		if (warnedSecond && remaining > rules.warnSecondSeconds() + rules.rearmMargin()) {
			warnedSecond = false;
		}
		if (remaining <= rules.warnSecondSeconds()) {
			if (!warnedSecond) {
				events.add(FlightEvent.WARN_SECOND);
				warnedSecond = true;
			}
			warnedFirst = true; // erste Warnung ist damit ueberholt
		} else if (remaining <= rules.warnFirstSeconds() && !warnedFirst) {
			events.add(FlightEvent.WARN_FIRST);
			warnedFirst = true;
		}
	}
}
