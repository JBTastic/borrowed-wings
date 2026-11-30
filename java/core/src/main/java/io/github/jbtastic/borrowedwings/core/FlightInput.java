package io.github.jbtastic.borrowedwings.core;

/**
 * State per tick.
 *
 * @param flyingRequested  player wants to fly (vanilla flag {@code abilities.flying})
 * @param canStart         minimum values for starting are met
 * @param empty            resource no longer suffices
 * @param remainingSeconds estimated remaining flight time
 * @param restricted       a restriction is active (water, lava, riding, combat lock)
 * @param onGround         player is standing on the ground
 */
public record FlightInput(boolean flyingRequested, boolean canStart, boolean empty, double remainingSeconds,
		boolean restricted, boolean onGround) {
}
