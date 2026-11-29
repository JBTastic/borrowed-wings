package io.github.jbtastic.borrowedwings.core;

/** Kostenrechnung pro Zeitschritt. */
public final class CostModel {
	private CostModel() {
	}

	/**
	 * Kosten fuer einen Zeitschritt.
	 *
	 * @param seconds    Dauer des Schritts (1 Tick = 0,05 s), &gt;= 0
	 * @param horizontal horizontal zurueckgelegte Strecke in Bloecken, &gt;= 0
	 * @param dy         vertikale Bewegung in Bloecken; nur Steigen (dy &gt; 0) kostet extra
	 */
	public static double cost(ResourceCosts costs, double seconds, double horizontal, double dy) {
		ResourceCosts.requireNonNegative("seconds", seconds);
		ResourceCosts.requireNonNegative("horizontal", horizontal);
		if (!Double.isFinite(dy)) {
			throw new IllegalArgumentException("dy muss endlich sein: " + dy);
		}
		return costs.perSecond() * seconds
				+ costs.perBlockHorizontal() * horizontal
				+ costs.perBlockUp() * Math.max(0.0, dy);
	}
}
