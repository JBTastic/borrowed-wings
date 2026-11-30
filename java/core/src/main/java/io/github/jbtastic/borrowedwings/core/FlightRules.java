package io.github.jbtastic.borrowedwings.core;

/**
 * Rules for the flight sequence.
 *
 * @param warnFirstSeconds  first warning at this remaining time
 * @param warnSecondSeconds second warning at this remaining time (&lt;= first)
 * @param sinkTicks         duration of the sinking phase in ticks (20 ticks = 1 s)
 * @param rearmMargin       a warning is re-armed once the remaining time rises this many seconds
 *                          above its threshold
 */
public record FlightRules(double warnFirstSeconds, double warnSecondSeconds, int sinkTicks, double rearmMargin) {
	public static final FlightRules DEFAULT = new FlightRules(10.0, 5.0, 60, 2.0);

	public FlightRules {
		ResourceCosts.requireNonNegative("warnFirstSeconds", warnFirstSeconds);
		ResourceCosts.requireNonNegative("warnSecondSeconds", warnSecondSeconds);
		ResourceCosts.requireNonNegative("rearmMargin", rearmMargin);
		if (warnSecondSeconds > warnFirstSeconds) {
			throw new IllegalArgumentException("warnSecondSeconds must be <= warnFirstSeconds");
		}
		if (sinkTicks < 0) {
			throw new IllegalArgumentException("sinkTicks must be >= 0: " + sinkTicks);
		}
	}
}
