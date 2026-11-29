package io.github.jbtastic.borrowedwings.command;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.commands.CommandSourceStack;

/** Zahlen fuer Befehlsmeldungen: hoechstens 2 Nachkommastellen, Komma fuer deutsche Clients. */
final class Units {
	/** Vanilla: 4,0 Erschoepfung = 1 Saettigungspunkt bzw. eine halbe Hungerkeule. */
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
