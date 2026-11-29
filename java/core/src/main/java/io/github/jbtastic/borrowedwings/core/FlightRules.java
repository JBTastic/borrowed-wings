package io.github.jbtastic.borrowedwings.core;

/**
 * Regeln fuer den Flugablauf.
 *
 * @param warnFirstSeconds  erste Warnung bei dieser Restzeit
 * @param warnSecondSeconds zweite Warnung bei dieser Restzeit (&lt;= erste)
 * @param sinkTicks         Dauer der Sinkphase in Ticks (20 Ticks = 1 s)
 * @param rearmMargin       Warnung wird wieder scharf, wenn die Restzeit so viele Sekunden
 *                          ueber ihre Schwelle steigt
 */
public record FlightRules(double warnFirstSeconds, double warnSecondSeconds, int sinkTicks, double rearmMargin) {
	public static final FlightRules DEFAULT = new FlightRules(10.0, 5.0, 60, 2.0);

	public FlightRules {
		ResourceCosts.requireNonNegative("warnFirstSeconds", warnFirstSeconds);
		ResourceCosts.requireNonNegative("warnSecondSeconds", warnSecondSeconds);
		ResourceCosts.requireNonNegative("rearmMargin", rearmMargin);
		if (warnSecondSeconds > warnFirstSeconds) {
			throw new IllegalArgumentException("warnSecondSeconds muss <= warnFirstSeconds sein");
		}
		if (sinkTicks < 0) {
			throw new IllegalArgumentException("sinkTicks muss >= 0 sein: " + sinkTicks);
		}
	}
}
