package com.kalasawa.sacredsouls.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Lets the Spirit King's blast throw a copy of a block it tore up, without the block having to fall first. */
@Mixin(FallingBlockEntity.class)
public interface FallingBlockEntityAccessor {
	@Accessor("blockState")
	void sacredsouls$setBlockState(BlockState state);
}
