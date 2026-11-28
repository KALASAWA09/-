package com.kalasawa.sacredsouls.spirit;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The three branches of a spirit. Each branch is a fragment found in the world; devouring the fragment of the bound
 * spirit unlocks that branch's skill, and all three together unlock the spirit's own skill.
 */
public enum Branch {
	GUARD("guard"),
	RANGED("ranged"),
	MELEE("melee");

	public final String id;

	Branch(String id) {
		this.id = id;
	}

	public String itemId(Spirit spirit) {
		return spirit.itemId() + "_" + id;
	}

	/** How a devoured branch is remembered in the soul's devoured list. */
	public String key(Spirit spirit) {
		return "branch:" + spirit.id + ":" + id;
	}

	public MutableComponent displayName() {
		return Component.translatable("branch.sacredsouls." + id);
	}
}
