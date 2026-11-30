package io.github.jbtastic.borrowedwings.core;

/**
 * Smoothed countdown for the HUD display (see spec/countdown.json).
 *
 * <p>The server only sends the remaining time every few ticks, and the estimate fluctuates
 * while flying. The display therefore counts down in real time on its own and only takes
 * over new values in a damped way: small noise not at all, medium deviations partially, large
 * drops (e.g. switching to sprint flight) immediately, and increases gradually.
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

	/** New estimate from the server. */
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
			// never jump upwards, always adjust gradually
			display += (diff - DEAD_ZONE) * BLEND;
		} else if (abs > Math.max(SNAP_ABSOLUTE, SNAP_RELATIVE * seconds)) {
			display = seconds;
		} else {
			display += (diff + DEAD_ZONE) * BLEND;
		}
	}

	/** Real time passes. */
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
