package io.github.jbtastic.borrowedwings.core;

import java.util.List;

/**
 * Ergebnis pro Tick.
 *
 * @param mayFly            Vanilla-Flag {@code abilities.mayfly} setzen
 * @param resetFallDistance Fallhoehe in diesem Tick auf 0 setzen
 */
public record FlightOutput(FlightPhase phase, boolean mayFly, boolean resetFallDistance, List<FlightEvent> events) {
}
