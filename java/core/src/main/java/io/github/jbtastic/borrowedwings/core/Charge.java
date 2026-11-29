package io.github.jbtastic.borrowedwings.core;

/** Was in diesem Schritt abgebucht wird; {@code empty} = Flug kann nicht bezahlt werden. */
public record Charge(double xp, double hunger, boolean empty) {
}
