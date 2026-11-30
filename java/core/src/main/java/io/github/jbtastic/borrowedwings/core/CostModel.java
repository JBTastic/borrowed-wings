package io.github.jbtastic.borrowedwings.core;

/** Cost calculation per time step. */
public final class CostModel {
	private CostModel() {
	}

	/**
	 * Cost for one time step.
	 *
	 * @param seconds    duration of the step (1 tick = 0.05 s), &gt;= 0
	 * @param horizontal horizontal distance travelled in blocks, &gt;= 0
	 * @param dy         vertical movement in blocks; only climbing (dy &gt; 0) costs extra
	 */
	public static double cost(ResourceCosts costs, double seconds, double horizontal, double dy) {
		ResourceCosts.requireNonNegative("seconds", seconds);
		ResourceCosts.requireNonNegative("horizontal", horizontal);
		if (!Double.isFinite(dy)) {
			throw new IllegalArgumentException("dy must be finite: " + dy);
		}
		return costs.perSecond() * seconds
				+ costs.perBlockHorizontal() * horizontal
				+ costs.perBlockUp() * Math.max(0.0, dy);
	}
}
