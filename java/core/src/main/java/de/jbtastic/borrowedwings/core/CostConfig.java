package de.jbtastic.borrowedwings.core;

import java.util.Objects;

/** Costs for XP (in points) and hunger (as exhaustion). */
public record CostConfig(ResourceCosts xp, ResourceCosts hunger) {
	/** Default values, derived in CONTRIBUTING.md ("Design notes"). */
	public static final CostConfig DEFAULT = new CostConfig(
			new ResourceCosts(1.5, 0.15, 0.25),
			new ResourceCosts(0.3, 0.1, 0.15));

	public CostConfig {
		Objects.requireNonNull(xp, "xp");
		Objects.requireNonNull(hunger, "hunger");
	}
}
