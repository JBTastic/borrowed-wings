package io.github.jbtastic.borrowedwings.client;

import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.core.FlightRules;
import io.github.jbtastic.borrowedwings.core.HudText;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Remaining flight time next to the hotbar (on the side without the offhand slot), only while
 * flying or sinking. White = enough, yellow = first warning, red = second warning/sinking.
 */
final class FlightHud {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int YELLOW = 0xFFFFFF55;
	private static final int RED = 0xFFFF5555;
	private static final int HOTBAR_HALF_WIDTH = 91;
	private static final int GAP = 6;

	private FlightHud() {
	}

	static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		FlightStatusPayload s = ClientFlightState.last();
		if (s == null || s.phase() == FlightPhase.IDLE || !ConfigManager.get().hudEnabled()) {
			return;
		}
		String text;
		int color;
		if (s.phase() == FlightPhase.SINKING) {
			text = "✈ !";
			color = RED;
		} else {
			double seconds = ClientFlightState.displaySeconds();
			text = "\u2708 " + HudText.format(seconds);
			FlightRules rules = new FlightRules(s.warnFirst(), s.warnSecond(), 0, 0);
			color = switch (HudText.level(seconds, rules)) {
				case NORMAL -> WHITE;
				case WARN -> YELLOW;
				case CRITICAL -> RED;
			};
		}
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int center = g.guiWidth() / 2;
		boolean offhandLeft = mc.options.mainHand().get() == HumanoidArm.RIGHT;
		int x = offhandLeft ? center + HOTBAR_HALF_WIDTH + GAP : center - HOTBAR_HALF_WIDTH - GAP - font.width(text);
		int y = g.guiHeight() - 15;
		g.text(font, text, x, y, color, true);
	}
}
