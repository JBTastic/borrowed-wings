package io.github.jbtastic.borrowedwings.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** Pruefungen fuer Orte, an denen nicht geflogen werden darf. */
final class Restrictions {
	private Restrictions() {
	}

	/**
	 * Steht der Spieler mit Fuessen oder Kopf in der Fluessigkeit? Prueft die Bloecke direkt,
	 * statt sich auf Vanillas Wasser-Flag zu verlassen (das wird erst im Entity-Tick aktualisiert).
	 */
	static boolean inFluid(ServerPlayer player, TagKey<Fluid> fluid) {
		Level level = player.level();
		BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.1, player.getZ());
		BlockPos eyes = BlockPos.containing(player.getEyePosition());
		return level.getFluidState(feet).is(fluid) || level.getFluidState(eyes).is(fluid);
	}
}
