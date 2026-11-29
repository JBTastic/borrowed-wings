package io.github.jbtastic.borrowedwings.core;

/**
 * Kosten einer Ressource: pro Sekunde (auch beim Schweben), pro Block horizontal,
 * pro Block aufwaerts. Alle Werte muessen endlich und &gt;= 0 sein.
 */
public record ResourceCosts(double perSecond, double perBlockHorizontal, double perBlockUp) {
	public ResourceCosts {
		requireNonNegative("perSecond", perSecond);
		requireNonNegative("perBlockHorizontal", perBlockHorizontal);
		requireNonNegative("perBlockUp", perBlockUp);
	}

	static void requireNonNegative(String name, double value) {
		if (!Double.isFinite(value) || value < 0) {
			throw new IllegalArgumentException(name + " muss endlich und >= 0 sein: " + value);
		}
	}
}
