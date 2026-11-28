package com.kalasawa.sacredsouls.skill;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import com.kalasawa.sacredsouls.spirit.Branch;
import com.kalasawa.sacredsouls.spirit.Spirit;

/** Active skills: four per spirit (its own skill and one per branch), plus the Spirit King ultimate. */
public enum Skill {
	FIRE("fire", Spirit.FIRE, 90, 24),
	LIGHT("light", Spirit.LIGHT, 80, 30),
	WATER("water", Spirit.WATER, 80, 16),
	DEATH("death", Spirit.DEATH, 100, 20),
	DARKNESS("darkness", Spirit.DARKNESS, 110, 14),
	LIGHTNING("lightning", Spirit.LIGHTNING, 70, 12),
	ICE("ice", Spirit.ICE, 95, 20),
	BLOOD("blood", Spirit.BLOOD, 120, 12),
	KING("king", null, 10 * 60, 0),
	// Branch skills: the guard aura, the summoned volley and the elemental slash of each spirit.
	FIRE_GUARD("fire_guard", Spirit.FIRE, Branch.GUARD, 60, 10),
	FIRE_RANGED("fire_ranged", Spirit.FIRE, Branch.RANGED, 40, 10),
	FIRE_MELEE("fire_melee", Spirit.FIRE, Branch.MELEE, 30, 4),
	LIGHT_GUARD("light_guard", Spirit.LIGHT, Branch.GUARD, 60, 10),
	LIGHT_RANGED("light_ranged", Spirit.LIGHT, Branch.RANGED, 40, 10),
	LIGHT_MELEE("light_melee", Spirit.LIGHT, Branch.MELEE, 30, 4),
	WATER_GUARD("water_guard", Spirit.WATER, Branch.GUARD, 60, 10),
	WATER_RANGED("water_ranged", Spirit.WATER, Branch.RANGED, 40, 10),
	WATER_MELEE("water_melee", Spirit.WATER, Branch.MELEE, 30, 4),
	DEATH_GUARD("death_guard", Spirit.DEATH, Branch.GUARD, 60, 10),
	DEATH_RANGED("death_ranged", Spirit.DEATH, Branch.RANGED, 40, 10),
	DEATH_MELEE("death_melee", Spirit.DEATH, Branch.MELEE, 30, 4),
	DARKNESS_GUARD("darkness_guard", Spirit.DARKNESS, Branch.GUARD, 60, 10),
	DARKNESS_RANGED("darkness_ranged", Spirit.DARKNESS, Branch.RANGED, 40, 10),
	DARKNESS_MELEE("darkness_melee", Spirit.DARKNESS, Branch.MELEE, 30, 4),
	LIGHTNING_GUARD("lightning_guard", Spirit.LIGHTNING, Branch.GUARD, 60, 10),
	LIGHTNING_RANGED("lightning_ranged", Spirit.LIGHTNING, Branch.RANGED, 40, 10),
	LIGHTNING_MELEE("lightning_melee", Spirit.LIGHTNING, Branch.MELEE, 30, 4),
	ICE_GUARD("ice_guard", Spirit.ICE, Branch.GUARD, 60, 10),
	ICE_RANGED("ice_ranged", Spirit.ICE, Branch.RANGED, 40, 10),
	ICE_MELEE("ice_melee", Spirit.ICE, Branch.MELEE, 30, 4),
	BLOOD_GUARD("blood_guard", Spirit.BLOOD, Branch.GUARD, 60, 10),
	BLOOD_RANGED("blood_ranged", Spirit.BLOOD, Branch.RANGED, 40, 10),
	BLOOD_MELEE("blood_melee", Spirit.BLOOD, Branch.MELEE, 30, 4);

	public static final int SHARED_COOLDOWN_TICKS = 80;

	public final String id;
	public final Spirit spirit;
	/** The branch this skill belongs to, or null for a spirit's own skill and the ultimate. */
	public final Branch branch;
	public final int cooldownTicks;
	/** Warning time before the skill lands. The ultimate reads its own from the config. */
	public final int castTicks;

	Skill(String id, Spirit spirit, int cooldownSeconds, int castTicks) {
		this(id, spirit, null, cooldownSeconds, castTicks);
	}

	Skill(String id, Spirit spirit, Branch branch, int cooldownSeconds, int castTicks) {
		this.id = id;
		this.spirit = spirit;
		this.branch = branch;
		this.cooldownTicks = cooldownSeconds * 20;
		this.castTicks = castTicks;
	}

	public MutableComponent displayName() {
		return Component.translatable("skill.sacredsouls." + id);
	}

	/** The spirit's own skill (not a branch skill). */
	public static Skill of(Spirit spirit) {
		for (Skill skill : values()) {
			if (skill.spirit == spirit && skill.branch == null) {
				return skill;
			}
		}
		return null;
	}

	/** The skill of one branch of a spirit. */
	public static Skill of(Spirit spirit, Branch branch) {
		for (Skill skill : values()) {
			if (skill.spirit == spirit && skill.branch == branch) {
				return skill;
			}
		}
		return null;
	}

	/** A spirit's four skills in wheel order: its own skill, then guard, ranged and melee. */
	public static java.util.List<Skill> kit(Spirit spirit) {
		java.util.List<Skill> kit = new java.util.ArrayList<>();
		kit.add(of(spirit));
		for (Branch branch : Branch.values()) {
			kit.add(of(spirit, branch));
		}
		return kit;
	}

	public static Skill byId(String id) {
		for (Skill skill : values()) {
			if (skill.id.equals(id)) {
				return skill;
			}
		}
		return null;
	}
}
