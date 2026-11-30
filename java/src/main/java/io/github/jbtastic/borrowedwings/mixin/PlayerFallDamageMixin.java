package io.github.jbtastic.borrowedwings.mixin;

import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla skips fall damage as soon as a player is ALLOWED to fly ({@code mayfly}) - the
 * creative rule. In survival, fall damage should only be skipped while actually flying.
 * Invulnerable players (creative) keep the vanilla behavior.
 */
@Mixin(Player.class)
public abstract class PlayerFallDamageMixin {
	@Redirect(method = "causeFallDamage",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z"))
	private boolean borrowedWings$noFallDamageOnlyWhileFlying(Abilities abilities) {
		if (abilities.invulnerable) {
			return abilities.mayfly;
		}
		return abilities.mayfly && abilities.flying;
	}
}
