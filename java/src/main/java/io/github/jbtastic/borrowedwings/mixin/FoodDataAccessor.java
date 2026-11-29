package io.github.jbtastic.borrowedwings.mixin;

import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Vanilla hat keinen Getter fuer die aktuelle Erschoepfung; wir brauchen sie fuer die Restzeit. */
@Mixin(FoodData.class)
public interface FoodDataAccessor {
	@Accessor("exhaustionLevel")
	float borrowedWings$getExhaustion();
}
