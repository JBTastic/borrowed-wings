package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.client.ClientFlightState;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

/** Abnahme: echter Dedicated Server + Client mit Mod. Flug, XP-Abzug und HUD ueber das Netzwerk. */
@SuppressWarnings("UnstableApiUsage")
public class DedicatedServerClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void doubleJump(ClientGameTestContext context) {
		for (int i = 0; i < 2; i++) {
			context.getInput().holdKey(o -> o.keyJump);
			context.waitTicks(2);
			context.getInput().releaseKey(o -> o.keyJump);
			context.waitTicks(2);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestDedicatedServerContext server = context.worldBuilder().createServer();
				TestDedicatedServerConnection connection = server.connect()) {
			connection.waitForChunksRender();
			server.runCommand("gamemode survival @a");
			server.runCommand("xp set @a 30 levels");
			server.runCommand("xp set @a 0 points");
			context.waitTicks(20);
			check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAbilities().mayfly),
					"Server erlaubt den Flug");

			doubleJump(context);
			context.waitTicks(40);
			check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAbilities().flying),
					"Doppelsprung startet den Flug auf dem Dedicated Server");
			int level = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().experienceLevel);
			check(level == 29, "XP wird abgezogen (Level " + level + ")");
			FlightStatusPayload status = context.computeOnClient(mc -> ClientFlightState.last());
			check(status != null && status.phase() == FlightPhase.FLYING, "HUD-Daten kommen ueber das Netzwerk: " + status);
			context.takeScreenshot("borrowed-wings-dedicated-server");
		}
	}
}
