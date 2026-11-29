package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.client.ClientFlightState;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ende-zu-Ende im echten Client: Doppelsprung startet den Flug, XP sinkt, das HUD zeigt die
 * Restzeit. Danach landen und pruefen, dass die Anzeige verschwindet.
 */
@SuppressWarnings("UnstableApiUsage")
public class FlightClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Sprungtaste zweimal kurz druecken (je 2 Ticks halten, wie ein Mensch). */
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
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("xp set @a 30 levels");
			world.getServer().runCommand("xp set @a 0 points");
			context.waitTicks(20);

			check(world.getServer().computeOnServer(s -> player(s).getAbilities().mayfly),
					"mit 30 Level darf der Spieler fliegen");

			// Doppelsprung wie im Kreativmodus
			doubleJump(context);
			context.waitTicks(5);
			check(world.getServer().computeOnServer(s -> player(s).getAbilities().flying),
					"Doppelsprung startet den Flug");

			context.waitTicks(60);
			long level = world.getServer().computeOnServer(s -> (long) player(s).experienceLevel);
			float progress = world.getServer().computeOnServer(s -> player(s).experienceProgress);
			check(level < 30 || progress > 0 && level == 29, "XP wird verbraucht (Level " + level + ")");

			FlightStatusPayload status = context.computeOnClient(mc -> ClientFlightState.last());
			check(status != null && status.phase() == FlightPhase.FLYING, "HUD kennt den Flug: " + status);
			check(status.remainingSeconds() > 60, "Restzeit plausibel: " + status.remainingSeconds());
			context.takeScreenshot("borrowed-wings-hud-flying");

			// Anzeige zaehlt beim Schweben gleichmaessig herunter (kein Springen um 0,67 s).
			double previous = context.computeOnClient(mc -> ClientFlightState.displaySeconds());
			double first = previous;
			for (int i = 0; i < 40; i++) {
				context.waitTick();
				double now = context.computeOnClient(mc -> ClientFlightState.displaySeconds());
				double step = previous - now;
				check(step >= -0.01 && step <= 0.15, "Anzeige springt um " + step + " s (Tick " + i + ")");
				previous = now;
			}
			double drop = first - previous;
			check(drop > 1.7 && drop < 2.3, "in 2 s sinkt die Anzeige um ca. 2 s, war " + drop);

			// Flug ausschalten (Doppelsprung) -> HUD verschwindet
			doubleJump(context);
			context.waitTicks(40);
			check(!world.getServer().computeOnServer(s -> player(s).getAbilities().flying), "Flug beendet");
			FlightStatusPayload after = context.computeOnClient(mc -> ClientFlightState.last());
			check(after != null && after.phase() == FlightPhase.IDLE, "HUD meldet Landung: " + after);
		}
	}
}
