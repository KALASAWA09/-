package com.kalasawa.sacredsouls.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import com.kalasawa.sacredsouls.soul.ModAttachments;
import com.kalasawa.sacredsouls.soul.SoulData;
import com.kalasawa.sacredsouls.spirit.Spirit;
import com.kalasawa.sacredsouls.title.SoulTitle;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/**
	 * Water spirit: a player who carries the water spirit (or is Spirit King) counts as wet while holding a riptide
	 * trident, so riptide works without rain or water. Runs on both sides, because the client also checks before
	 * it starts the throw.
	 */
	@Inject(method = "isInWaterOrRain", at = @At("HEAD"), cancellable = true)
	private void sacredsouls$riptideAnywhere(CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof Player player)) {
			return;
		}
		SoulData data = player.getAttached(ModAttachments.SOUL);
		if (data == null || data.isSoulless() || (data.spirit() != Spirit.WATER && data.soulTitle() != SoulTitle.SPIRIT_KING)) {
			return;
		}
		if (riptide(player, player.getMainHandItem()) || riptide(player, player.getOffhandItem())) {
			cir.setReturnValue(true);
		}
	}

	private static boolean riptide(Player player, ItemStack stack) {
		return stack.is(Items.TRIDENT) && EnchantmentHelper.getTridentSpinAttackStrength(stack, player) > 0;
	}
}
