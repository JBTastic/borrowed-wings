package io.github.jbtastic.borrowedwings.core;

/**
 * Exaktes XP-Konto in ganzen Punkten mit Bruchteil-Akku.
 *
 * <p>Kosten werden aufsummiert; faellig werden nur ganze Punkte. So gehen auch sehr kleine
 * Kosten pro Tick nicht verloren, und es entstehen keine float-Rundungsfehler wie in Vanilla.
 */
public final class XpAccount {
	/** Toleranz gegen Gleitkomma-Fehler beim Aufsummieren (10 x 0,1 soll genau 1 sein). */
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
	 * Bucht Kosten ab.
	 *
	 * @return {@code true}, wenn die Kosten bezahlt werden konnten; {@code false}, wenn das
	 *         Konto dafuer nicht reicht (es wird dann auf 0 gesetzt)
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

	/** Gesammelter Bruchteil, der noch keinen ganzen Punkt ergibt (0 &lt;= x &lt; 1). */
	public double pendingFraction() {
		return pending;
	}

	/** Punkte minus angesammelter Bruchteil. */
	public double available() {
		return points - pending;
	}

	public boolean isEmpty() {
		return points == 0;
	}
}
