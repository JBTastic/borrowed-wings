package io.github.jbtastic.borrowedwings.core;

/**
 * Exact XP account in whole points with a fraction accumulator.
 *
 * <p>Costs are summed up; only whole points are deducted. This way even very small costs per
 * tick are not lost, and there are no float rounding errors like in vanilla.
 */
public final class XpAccount {
	/** Tolerance against floating-point errors when summing up (10 x 0.1 should be exactly 1). */
	private static final double EPS = 1e-9;

	private long points;
	private double pending;

	public XpAccount(long points) {
		if (points < 0) {
			throw new IllegalArgumentException("points < 0: " + points);
		}
		this.points = points;
	}

	/**
	 * Charges a cost.
	 *
	 * @return {@code true} if the cost could be paid; {@code false} if the account does not
	 *         cover it (it is then set to 0)
	 */
	public boolean charge(double cost) {
		ResourceCosts.requireNonNegative("cost", cost);
		double due = pending + cost;
		long whole = (long) Math.floor(due + EPS);
		if (whole > points || (points == 0 && cost > 0)) {
			points = 0;
			pending = 0;
			return false;
		}
		points -= whole;
		pending = Math.max(0.0, due - whole);
		if (pending < EPS) {
			pending = 0;
		}
		return true;
	}

	public long points() {
		return points;
	}

	/** Accumulated fraction that does not yet add up to a whole point (0 &lt;= x &lt; 1). */
	public double pendingFraction() {
		return pending;
	}

	/** Points minus the accumulated fraction. */
	public double available() {
		return points - pending;
	}

	public boolean isEmpty() {
		return points == 0;
	}
}
