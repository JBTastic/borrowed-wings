package io.github.jbtastic.borrowedwings.core;

/** Moving average of the cost per tick over the last {@code window} ticks, expressed per second. */
public final class RateEstimator {
	private static final int TICKS_PER_SECOND = 20;

	private final double[] samples;
	private int next;
	private int count;

	public RateEstimator(int window) {
		if (window < 1) {
			throw new IllegalArgumentException("window must be >= 1: " + window);
		}
		samples = new double[window];
	}

	public void add(double costPerTick) {
		ResourceCosts.requireNonNegative("costPerTick", costPerTick);
		samples[next] = costPerTick;
		next = (next + 1) % samples.length;
		count = Math.min(count + 1, samples.length);
	}

	public double ratePerSecond() {
		if (count == 0) {
			return 0.0;
		}
		double sum = 0;
		for (int i = 0; i < count; i++) {
			sum += samples[i];
		}
		return sum / count * TICKS_PER_SECOND;
	}

	public void reset() {
		next = 0;
		count = 0;
	}
}
