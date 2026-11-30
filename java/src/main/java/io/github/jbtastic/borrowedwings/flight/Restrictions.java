package io.github.jbtastic.borrowedwings.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** Checks for places where flying is not allowed. */
final class Restrictions {
	private Restrictions() {
	}

	/**
	 * Are the player's feet or head in the fluid? Checks the blocks directly instead of
	 * relying on vanilla's water flag (which is only updated during the entity tick).
	 */
	static boolean inFluid(ServerPlayer player, TagKey<Fluid> fluid) {
		Level level = player.level();
		BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.1, player.getZ());
		BlockPos eyes = BlockPos.containing(player.getEyePosition());
		return level.getFluidState(feet).is(fluid) || level.getFluidState(eyes).is(fluid);
	}
}
