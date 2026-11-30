package io.github.jbtastic.borrowedwings.core;

/**
 * Costs of one resource: per second (also while hovering), per block horizontally,
 * per block upwards. All values must be finite and &gt;= 0.
 */
public record ResourceCosts(double perSecond, double perBlockHorizontal, double perBlockUp) {
	public ResourceCosts {
		requireNonNegative("perSecond", perSecond);
		requireNonNegative("perBlockHorizontal", perBlockHorizontal);
		requireNonNegative("perBlockUp", perBlockUp);
	}

	static void requireNonNegative(String name, double value) {
		if (!Double.isFinite(value) || value < 0) {
			throw new IllegalArgumentException(name + " must be finite and >= 0: " + value);
		}
	}
}
