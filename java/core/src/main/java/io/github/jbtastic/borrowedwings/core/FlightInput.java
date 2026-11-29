package io.github.jbtastic.borrowedwings.core;

/**
 * Zustand pro Tick.
 *
 * @param flyingRequested  Spieler will fliegen (Vanilla-Flag {@code abilities.flying})
 * @param canStart         Mindestwerte zum Starten erfuellt
 * @param empty            Ressource reicht nicht mehr
 * @param remainingSeconds geschaetzte Restflugzeit
 * @param restricted       Einschraenkung aktiv (Wasser, Lava, Reiten, Kampfsperre)
 * @param onGround         Spieler steht auf dem Boden
 */
public record FlightInput(boolean flyingRequested, boolean canStart, boolean empty, double remainingSeconds,
		boolean restricted, boolean onGround) {
}
