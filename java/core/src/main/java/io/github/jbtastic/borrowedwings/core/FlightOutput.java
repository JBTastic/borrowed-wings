package io.github.jbtastic.borrowedwings.core;

import java.util.List;

/**
 * Result per tick.
 *
 * @param mayFly            value for the vanilla flag {@code abilities.mayfly}
 * @param resetFallDistance reset the fall distance to 0 in this tick
 */
public record FlightOutput(FlightPhase phase, boolean mayFly, boolean resetFallDistance, List<FlightEvent> events) {
}
