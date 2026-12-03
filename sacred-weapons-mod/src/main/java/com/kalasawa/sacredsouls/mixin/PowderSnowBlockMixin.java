package com.kalasawa.sacredsouls.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;

import com.kalasawa.sacredsouls.soul.ModAttachments;
import com.kalasawa.sacredsouls.soul.SoulData;
import com.kalasawa.sacredsouls.title.SoulTitle;

/** The King in the North walks on powder snow as if in leather boots. Runs on both sides: movement is client-side. */
@Mixin(PowderSnowBlock.class)
public abstract class PowderSnowBlockMixin {
	@Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
	private static void sacredsouls$northWalks(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof Player player) {
			SoulData data = player.getAttached(ModAttachments.SOUL);
			if (data != null && !data.isSoulless() && data.soulTitle() == SoulTitle.NORTH_KING) {
				cir.setReturnValue(true);
			}
		}
	}
}
