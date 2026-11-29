package com.kalasawa.sacredsouls.skill;

import com.kalasawa.sacredsouls.SacredSouls;
import com.kalasawa.sacredsouls.spirit.Spirit;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The melee branch coats the held weapon in its element: for a few seconds the item in the main hand is drawn with
 * the element's blade model (models/item/coat_<id>). The item's own model is remembered on the stack and put back
 * when the time is up, on death and on leaving, so nothing stays changed.
 */
public final class Coating {
	private static final String KEY = "sacredsouls_coat";

	private Coating() {
	}

	/** Coats the main-hand item until the given game time. Does nothing with an empty hand. */
	public static void apply(ServerPlayer player, Spirit element, long until) {
		ItemStack stack = player.getMainHandItem();
		if (stack.isEmpty()) {
			return;
		}
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		CompoundTag coat = tag.getCompoundOrEmpty(KEY);
		if (!coat.contains("model")) {
			Identifier own = stack.get(DataComponents.ITEM_MODEL);
			coat.putString("model", own == null ? "" : own.toString());
		}
		coat.putLong("until", until);
		tag.put(KEY, coat);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.ITEM_MODEL, SacredSouls.id("coat_" + element.id));
	}

	/** Every second: uncoats anything in the inventory whose time is up. */
	public static void tick(ServerPlayer player) {
		long now = player.level().getGameTime();
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (coated(stack) && untilOf(stack) <= now) {
				restore(stack);
			}
		}
		ItemStack carried = player.containerMenu.getCarried();
		if (coated(carried) && untilOf(carried) <= now) {
			restore(carried);
		}
	}

	/** Uncoats everything the player has, whatever the time (death, leaving). */
	public static void restoreAll(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			restore(inventory.getItem(i));
		}
		restore(player.containerMenu.getCarried());
	}

	static boolean coated(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.CUSTOM_DATA)
				&& stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(KEY);
	}

	private static long untilOf(ItemStack stack) {
		return stack.get(DataComponents.CUSTOM_DATA).copyTag().getCompoundOrEmpty(KEY).getLongOr("until", 0L);
	}

	/** Puts the item's own model back and forgets the coating. */
	public static void restore(ItemStack stack) {
		if (!coated(stack)) {
			return;
		}
		CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
		String own = tag.getCompoundOrEmpty(KEY).getStringOr("model", "");
		tag.remove(KEY);
		if (own.isEmpty()) {
			stack.remove(DataComponents.ITEM_MODEL);
		} else {
			// Setting the item's default model drops the change entirely, so the stack stacks as before.
			stack.set(DataComponents.ITEM_MODEL, Identifier.parse(own));
		}
		if (tag.isEmpty()) {
			stack.remove(DataComponents.CUSTOM_DATA);
		} else {
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		}
	}
}
