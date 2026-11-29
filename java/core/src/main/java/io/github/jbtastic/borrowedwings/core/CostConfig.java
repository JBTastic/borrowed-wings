package io.github.jbtastic.borrowedwings.core;

import java.util.Objects;

/** Kosten fuer XP (in Punkten) und Hunger (als Erschoepfung). */
public record CostConfig(ResourceCosts xp, ResourceCosts hunger) {
	/** Standardwerte, hergeleitet in docs/PLAN.md ("Standardkosten"). */
	public static final CostConfig DEFAULT = new CostConfig(
			new ResourceCosts(1.5, 0.15, 0.25),
			new ResourceCosts(0.3, 0.1, 0.15));

	public CostConfig {
		Objects.requireNonNull(xp, "xp");
		Objects.requireNonNull(hunger, "hunger");
	}
}
