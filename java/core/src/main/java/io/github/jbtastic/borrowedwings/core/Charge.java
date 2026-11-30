package io.github.jbtastic.borrowedwings.core;

/** What is charged in this step; {@code empty} = the flight cannot be paid for. */
public record Charge(double xp, double hunger, boolean empty) {
}
