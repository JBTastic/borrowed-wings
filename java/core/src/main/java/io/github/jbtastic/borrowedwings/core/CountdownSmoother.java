package io.github.jbtastic.borrowedwings.core;

/**
 * Smoothed countdown for the HUD display (see spec/countdown.json).
 *
 * <p>The server only sends the remaining time every few ticks, and the estimate changes while the
 * consumption measurement catches up with a new behavior (climbing, traveling, hovering). The
 * display and the last server estimate both count down in real time; on every tick the display
 * moves towards the estimate by a fraction of the error beyond a dead zone. Small noise is
 * ignored, the display never jumps up, large drops are applied at once, and after a change in
 * behavior the display settles within about 2 s.
 */
public final class CountdownSmoother {
	private static final double DEAD_ZONE = 1.0;
	private static final double SNAP_ABSOLUTE = 3.0;
	private static final double SNAP_RELATIVE = 0.10;
	private static final double CORRECTION_PER_SECOND = 3.0;

	private double display = Double.NaN;
	private double target = Double.NaN;

	public double deadZone() {
		return DEAD_ZONE;
	}

	public double snapAbsolute() {
		return SNAP_ABSOLUTE;
	}

	public double snapRelative() {
		return SNAP_RELATIVE;
	}

	public double correctionPerSecond() {
		return CORRECTION_PER_SECOND;
	}

	/** New estimate from the server. */
	public void target(double seconds) {
		if (Double.isNaN(display) || !Double.isFinite(display) || !Double.isFinite(seconds)) {
			display = seconds;
			target = seconds;
			return;
		}
		target = seconds;
		if (display - seconds > Math.max(SNAP_ABSOLUTE, SNAP_RELATIVE * seconds)) {
			display = seconds;
		}
	}

	/** Real time passes. */
	public void tick(double dtSeconds) {
		if (!Double.isFinite(display)) {
			return;
		}
		display = Math.max(0.0, display - dtSeconds);
		target = Math.max(0.0, target - dtSeconds);
		double error = target - display;
		if (Math.abs(error) > DEAD_ZONE) {
			display += (error - Math.copySign(DEAD_ZONE, error)) * CORRECTION_PER_SECOND * dtSeconds;
			display = Math.max(0.0, display);
		}
	}

	public double display() {
		return display;
	}

	public void reset() {
		display = Double.NaN;
		target = Double.NaN;
	}
}
