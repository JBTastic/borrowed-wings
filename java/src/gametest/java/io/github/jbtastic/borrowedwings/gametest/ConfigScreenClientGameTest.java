package io.github.jbtastic.borrowedwings.gametest;

import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.gui.YACLScreen;
import io.github.jbtastic.borrowedwings.client.BorrowedWingsModMenu;
import io.github.jbtastic.borrowedwings.client.ConfigScreens;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.ConfigDraft;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceMode;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;

/** Config-Bildschirm oeffnen, Screenshot, Speichern pruefen, Mod-Menu-Eintrag pruefen. */
@SuppressWarnings("UnstableApiUsage")
public class ConfigScreenClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ModConfig before = ConfigManager.get();
		try {
			ConfigDraft draft = ConfigDraft.of(before);
			YetAnotherConfigLib yacl = context.computeOnClient(mc -> ConfigScreens.build(draft));
			context.setScreen(() -> yacl.generateScreen(null));
			context.waitTicks(10);
			Screen screen = context.computeOnClient(mc -> mc.gui.screen());
			check(screen instanceof YACLScreen, "YACL-Bildschirm offen: " + screen);
			context.takeScreenshot("borrowed-wings-config");

			// Speichern uebernimmt den Entwurf
			draft.mode = ResourceMode.HUNGER;
			draft.xpPerSecond = 4.0;
			context.runOnClient(mc -> yacl.saveFunction().run());
			check(ConfigManager.get().mode() == ResourceMode.HUNGER, "Modus gespeichert");
			check(ConfigManager.get().costs().xp().perSecond() == 4.0, "Kosten gespeichert");

			// Ungueltiger Entwurf aendert nichts
			draft.warnSecondSeconds = 99;
			context.runOnClient(mc -> yacl.saveFunction().run());
			check(ConfigManager.get().warnSecondSeconds() == 5.0, "ungueltige Werte werden nicht gespeichert");

			// Mod Menu liefert denselben Bildschirm
			Screen fromModMenu = context.computeOnClient(mc ->
					new BorrowedWingsModMenu().getModConfigScreenFactory().create(null));
			check(fromModMenu instanceof YACLScreen, "Mod Menu oeffnet die Config");
			context.setScreen(() -> null);
		} finally {
			ConfigManager.set(before);
		}
	}
}
