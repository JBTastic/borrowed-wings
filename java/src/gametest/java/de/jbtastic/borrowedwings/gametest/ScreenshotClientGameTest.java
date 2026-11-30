package de.jbtastic.borrowedwings.gametest;

import dev.isxander.yacl3.api.YetAnotherConfigLib;
import de.jbtastic.borrowedwings.client.ConfigScreens;
import de.jbtastic.borrowedwings.config.ConfigManager;
import de.jbtastic.borrowedwings.core.ConfigDraft;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Screenshots for the README (not a real test). Only runs when the environment variable
 * {@code BW_SCREENSHOTS} names an output folder:
 *
 * <pre>BW_SCREENSHOTS=$PWD/../docs/images env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew --no-daemon runClientGameTest</pre>
 */
@SuppressWarnings("UnstableApiUsage")
public class ScreenshotClientGameTest implements FabricClientGameTest {
	private static final int WIDTH = 1280;
	private static final int HEIGHT = 720;

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void shot(ClientGameTestContext context, Path dir, String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix()
				.withDestinationDir(dir));
	}

	/** Finds a nice spot (cherry grove, else meadow, else spawn) and returns x, surface y, z. */
	private static int[] spot(MinecraftServer server) {
		ServerLevel level = server.overworld();
		BlockPos origin = level.getRespawnData().pos();
		for (ResourceKey<Biome> biome : java.util.List.of(Biomes.CHERRY_GROVE, Biomes.MEADOW, Biomes.FLOWER_FOREST)) {
			var found = level.findClosestBiome3d(h -> h.is(biome), origin, 3000, 32, 64);
			if (found != null) {
				BlockPos p = found.getFirst();
				level.getChunk(p.getX() >> 4, p.getZ() >> 4);
				return new int[] {p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()), p.getZ()};
			}
		}
		level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
		return new int[] {origin.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, origin.getX(), origin.getZ()),
				origin.getZ()};
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String out = System.getenv("BW_SCREENSHOTS");
		if (out == null || out.isBlank()) {
			return;
		}
		Path dir = Path.of(out).toAbsolutePath();
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(8);
			mc.options.guiScale().set(3);
			mc.getWindow().setWindowed(WIDTH, HEIGHT);
		});
		context.waitTicks(20);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(s -> s.setSeed("borrowed-wings")).create()) {
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("time set 1000");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("gamerule advance_weather false");
			world.getServer().runCommand("gamerule spawn_mobs false");
			world.getServer().runCommand("xp set @a 30 levels");
			int[] p = world.getServer().computeOnServer(ScreenshotClientGameTest::spot);
			world.getServer().runCommand("tp @a " + p[0] + " " + (p[1] + 30) + " " + p[2] + " 150 20");
			world.getServer().runOnServer(s -> {
				ServerPlayer pl = player(s);
				pl.getAbilities().mayfly = true;
				pl.getAbilities().flying = true;
				pl.onUpdateAbilities();
			});
			// waitForChunksRender times out with software rendering; just give it time
			context.waitTicks(600);
			shot(context, dir, "flying");

			// /flight status in the chat
			context.runOnClient(mc -> mc.player.connection.sendCommand("flight"));
			context.waitTicks(10);
			shot(context, dir, "flight-command");

			// Warning: only a few seconds of XP left (wait until the chat has faded)
			context.waitTicks(220);
			world.getServer().runCommand("xp set @a 0 levels");
			world.getServer().runCommand("xp set @a 13 points");
			context.waitTicks(30);
			shot(context, dir, "warning");

			// Config screen over the world
			world.getServer().runCommand("xp set @a 30 levels");
			YetAnotherConfigLib yacl = context.computeOnClient(mc -> ConfigScreens.build(ConfigDraft.of(ConfigManager.get())));
			context.setScreen(() -> yacl.generateScreen(null));
			context.waitTicks(20);
			shot(context, dir, "config");
			context.setScreen(() -> null);
		}
	}
}
