package com.kalasawa.sacredsouls.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import com.kalasawa.sacredsouls.SacredSouls;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** หัวใจศิลา and ถ่านอัคคี change the damage amount before it is applied. */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float sacredsouls$modifyDamage(float amount, ServerLevel level, DamageSource source) {
		return SacredSouls.POWERS.modifyIncomingDamage((LivingEntity) (Object) this, source, amount);
	}
}
