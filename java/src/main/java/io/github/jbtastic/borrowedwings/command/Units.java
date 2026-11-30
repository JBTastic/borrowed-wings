package io.github.jbtastic.borrowedwings.command;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.commands.CommandSourceStack;

/** Numbers for command messages: at most 2 decimal places, decimal comma for German clients. */
final class Units {
	/** Vanilla: 4.0 exhaustion = 1 saturation point or half a drumstick. */
	static final double EXHAUSTION_PER_HALF_DRUMSTICK = 4.0;

	private Units() {
	}

	static String format(CommandSourceStack source, double value) {
		String s = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
		return german(source) ? s.replace('.', ',') : s;
	}

	private static boolean german(CommandSourceStack source) {
		return source.isPlayer() && source.getPlayer() != null
				&& source.getPlayer().clientInformation().language().startsWith("de");
	}
}
