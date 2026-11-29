package io.github.jbtastic.borrowedwings.mixin;

import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla ueberspringt Fallschaden, sobald ein Spieler fliegen DARF ({@code mayfly}) - die
 * Kreativ-Regel. Im Survival soll Fallschaden aber nur im Flug entfallen. Unverwundbare
 * (Kreativ) behalten das Vanilla-Verhalten.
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
