package io.github.jbtastic.borrowedwings.core;

/** Text and warning level for the HUD display. */
public final class HudText {
	private HudText() {
	}

	public enum Level {
		NORMAL, WARN, CRITICAL
	}

	/** Remaining time as m:ss or h:mm:ss, rounded up to whole seconds. */
	public static String format(double seconds) {
		if (Double.isNaN(seconds)) {
			return "?";
		}
		if (Double.isInfinite(seconds) && seconds > 0) {
			return "∞";
		}
		long total = seconds <= 0 ? 0 : (long) Math.ceil(seconds);
		long h = total / 3600;
		long m = (total % 3600) / 60;
		long s = total % 60;
		if (h > 0) {
			return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s);
		}
		return String.format(java.util.Locale.ROOT, "%d:%02d", m, s);
	}

	public static Level level(double seconds, FlightRules rules) {
		if (seconds <= rules.warnSecondSeconds()) {
			return Level.CRITICAL;
		}
		if (seconds <= rules.warnFirstSeconds()) {
			return Level.WARN;
		}
		return Level.NORMAL;
	}
}
