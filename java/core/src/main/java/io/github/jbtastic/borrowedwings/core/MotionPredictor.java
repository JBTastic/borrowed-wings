package io.github.jbtastic.borrowedwings.core;

/**
 * Predicts the steady movement per tick a flying player is heading for (see spec/estimate.json,
 * "motion").
 *
 * <p>In flight the speed approaches its final value geometrically, {@code d(n+1) = f * d(n) + a}.
 * Comparing the sums of the last two blocks of {@code k} samples gives the final speed without
 * knowing {@code a}, so the remaining time is right shortly after a change of behavior instead of
 * only after the acceleration (which takes several seconds sideways).
 */
public final class MotionPredictor {
	public static final int DEFAULT_WINDOW = 10;
	public static final int MIN_WINDOW = 5;
	public static final double HORIZONTAL_FRICTION = 0.91;
	public static final double VERTICAL_FRICTION = 0.6;

	private final int window;
	private final double[] horizontal;
	private final double[] vertical;
	private int next;
	private int count;

	public MotionPredictor() {
		this(DEFAULT_WINDOW);
	}

	public MotionPredictor(int window) {
		if (window < MIN_WINDOW) {
			throw new IllegalArgumentException("window must be >= " + MIN_WINDOW + ": " + window);
		}
		this.window = window;
		horizontal = new double[2 * window + 2];
		vertical = new double[2 * window + 2];
	}

	/** Movement of one tick: horizontal distance (&gt;= 0) and vertical movement. */
	public void add(double horizontalDistance, double dy) {
		ResourceCosts.requireNonNegative("horizontal", horizontalDistance);
		if (!Double.isFinite(dy)) {
			throw new IllegalArgumentException("dy must be finite: " + dy);
		}
		horizontal[next] = horizontalDistance;
		vertical[next] = dy;
		next = (next + 1) % horizontal.length;
		count = Math.min(count + 1, horizontal.length);
	}

	/** Predicted horizontal distance per tick (never below 0). */
	public double horizontal() {
		return Math.max(0.0, predict(horizontal, HORIZONTAL_FRICTION));
	}

	/** Predicted vertical movement per tick (negative = sinking). */
	public double vertical() {
		return predict(vertical, VERTICAL_FRICTION);
	}

	/** Predicted consumption per second for the given costs. */
	public double ratePerSecond(ResourceCosts costs) {
		return CostModel.cost(costs, 1.0, horizontal() * 20, vertical() * 20);
	}

	public void reset() {
		next = 0;
		count = 0;
	}

	/** i-th sample in chronological order (0 = oldest kept). */
	private double at(double[] samples, int i) {
		int oldest = (next - count + samples.length) % samples.length;
		return samples[(oldest + i) % samples.length];
	}

	/** Median of three; picks one of the values, so no rounding. */
	static double median(double a, double b, double c) {
		return Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
	}

	/**
	 * The kept samples in chronological order, each replaced by the median of itself and the next
	 * two (two fewer values). This removes a single tick in which two movement packets arrived
	 * (double movement, then none), which would otherwise shift the prediction by about 1/k.
	 */
	private double[] filtered(double[] samples) {
		if (count < 3) {
			double[] raw = new double[count];
			for (int i = 0; i < count; i++) {
				raw[i] = at(samples, i);
			}
			return raw;
		}
		double[] out = new double[count - 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = median(at(samples, i), at(samples, i + 1), at(samples, i + 2));
		}
		return out;
	}

	private double predict(double[] samples, double friction) {
		double[] s = filtered(samples);
		int n = s.length;
		if (n == 0) {
			return 0.0;
		}
		int k = Math.min(window, n / 2);
		if (k < MIN_WINDOW) {
			double sum = 0.0;
			for (int i = 0; i < n; i++) {
				sum += s[i];
			}
			return sum / n;
		}
		double early = 0.0;
		for (int i = n - 2 * k; i < n - k; i++) {
			early += s[i];
		}
		double late = 0.0;
		for (int i = n - k; i < n; i++) {
			late += s[i];
		}
		double fk = 1.0;
		for (int i = 0; i < k; i++) {
			fk *= friction;
		}
		return (late - fk * early) / (k * (1.0 - fk));
	}
}
