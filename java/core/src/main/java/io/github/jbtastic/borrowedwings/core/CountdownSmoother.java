package io.github.jbtastic.borrowedwings.core;

/**
 * Geglaetteter Countdown fuer die HUD-Anzeige (siehe spec/countdown.json).
 *
 * <p>Der Server schickt die Restzeit nur alle paar Ticks, und beim Fliegen schwankt die
 * Schaetzung. Die Anzeige zaehlt deshalb selbst in Echtzeit herunter und uebernimmt neue
 * Werte nur gedaempft: kleines Rauschen gar nicht, mittlere Abweichungen teilweise, grosse
 * Spruenge nach unten (z. B. Wechsel in den Sprintflug) sofort, nach oben gleitend.
 */
public final class CountdownSmoother {
	private static final double DEAD_ZONE = 1.0;
	private static final double SNAP_ABSOLUTE = 3.0;
	private static final double SNAP_RELATIVE = 0.10;
	private static final double BLEND = 0.3;

	private double display = Double.NaN;

	public double deadZone() {
		return DEAD_ZONE;
	}

	public double snapAbsolute() {
		return SNAP_ABSOLUTE;
	}

	public double snapRelative() {
		return SNAP_RELATIVE;
	}

	public double blend() {
		return BLEND;
	}

	/** Neue Schaetzung vom Server. */
	public void target(double seconds) {
		if (Double.isNaN(display) || !Double.isFinite(display) || !Double.isFinite(seconds)) {
			display = seconds;
			return;
		}
		double diff = seconds - display;
		double abs = Math.abs(diff);
		if (abs <= DEAD_ZONE) {
			return;
		}
		if (diff > 0) {
			// nach oben nie springen, immer gleitend anpassen
			display += (diff - DEAD_ZONE) * BLEND;
		} else if (abs > Math.max(SNAP_ABSOLUTE, SNAP_RELATIVE * seconds)) {
			display = seconds;
		} else {
			display += (diff + DEAD_ZONE) * BLEND;
		}
	}

	/** Echtzeit vergeht. */
	public void tick(double dtSeconds) {
		if (Double.isFinite(display)) {
			display = Math.max(0.0, display - dtSeconds);
		}
	}

	public double display() {
		return display;
	}

	public void reset() {
		display = Double.NaN;
	}
}
