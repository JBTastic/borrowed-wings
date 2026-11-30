package io.github.jbtastic.borrowedwings.gametest;

import com.mojang.authlib.GameProfile;
import io.github.jbtastic.borrowedwings.core.XpMath;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/**
 * Test player in survival mode. Vanilla's {@code makeMockServerPlayerInLevel()} is always in
 * creative mode and is therefore (rightly) ignored by the mod.
 */
final class TestPlayers {
	private TestPlayers() {
	}

	static ServerPlayer survival(GameTestHelper helper) {
		return survival(helper, "bw-test");
	}

	static ServerPlayer survival(GameTestHelper helper, String name) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		GameProfile profile = new GameProfile(UUID.randomUUID(), name);
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(server, level, profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		// A real client confirms that the world has loaded; until then the player is invulnerable.
		player.hasChangedDimension();
		markClientLoaded(player);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static void markClientLoaded(ServerPlayer player) {
		try {
			var method = player.connection.getClass().getDeclaredMethod("markClientLoaded");
			method.setAccessible(true);
			method.invoke(player.connection);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("markClientLoaded not found", e);
		}
	}

	static void setTotalXp(ServerPlayer player, long total) {
		player.setExperienceLevels(XpMath.levelForTotalPoints(total));
		player.setExperiencePoints((int) XpMath.pointsIntoLevel(total));
	}

	static long totalXp(ServerPlayer player) {
		return XpMath.totalPointsForLevel(player.experienceLevel)
				+ Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
	}
}
