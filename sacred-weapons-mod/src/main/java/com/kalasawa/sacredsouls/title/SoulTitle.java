package com.kalasawa.sacredsouls.title;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The 9 titles. One holder per server; a player holds at most one. */
public enum SoulTitle {
	WAR_GOD("war_god"),
	REAPER("reaper"),
	HEIR("heir"),
	NORTH_KING("king_in_the_north"),
	SPIRIT_KING("spirit_king"),
	BERSERKER("berserker"),
	NAMELESS_SHADOW("shadow_assassin"),
	GUARDIAN("guardian"),
	BORDERLESS("borderless");

	public final String id;

	SoulTitle(String id) {
		this.id = id;
	}

	public MutableComponent displayName() {
		return Component.translatable("title.sacredsouls." + id);
	}

	/** How to earn it. */
	public MutableComponent condition() {
		return Component.translatable("title.sacredsouls." + id + ".condition");
	}

	/** The always-on buff. */
	public MutableComponent buff() {
		return Component.translatable("title.sacredsouls." + id + ".buff");
	}

	/** The chance or trigger ability. */
	public MutableComponent proc() {
		return Component.translatable("title.sacredsouls." + id + ".proc");
	}

	/** Ids from before the titles were renamed, read as their new ones so saved worlds keep their titles. */
	public static String migrate(String id) {
		if ("devourer".equals(id)) {
			return "king_in_the_north";
		}
		if ("nameless_shadow".equals(id)) {
			return "shadow_assassin";
		}
		return id;
	}

	public static SoulTitle byId(String id) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		id = migrate(id);
		for (SoulTitle title : values()) {
			if (title.id.equals(id)) {
				return title;
			}
		}
		return null;
	}
}
