package com.kalasawa.sacredsouls.skill;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import com.kalasawa.sacredsouls.soul.Effects;
import com.kalasawa.sacredsouls.spirit.Spirit;

/**
 * Spirit fusion: when a fused branch skill hits, each element leaves its mark on the target. Two different marks on
 * one target within 3 seconds set off that pair's reaction. Eight spirits make 28 pairs; a fusion of N spirits can
 * set off N(N-1)/2 of them, so every combination from two to seven spirits plays differently.
 */
public final class Fusion {
	private static final int MARK_TICKS = 60;
	private static final int REACTION_COOLDOWN = 80;
	/** target -> element -> game time of its mark. */
	private static final Map<UUID, Map<Spirit, Long>> MARKS = new HashMap<>();
	/** "target|pair" -> game time the pair may react again on that target. */
	private static final Map<String, Long> READY = new HashMap<>();

	private Fusion() {
	}

	/** ทวิธาตุ .. สัปตธาตุ: the tier of a fusion of n spirits. */
	public static Component tier(int n) {
		return Component.translatable("fusion.sacredsouls.tier." + Math.max(1, Math.min(7, n)));
	}

	/** Extra damage of a fused skill: +8% per spirit beyond the first. */
	public static float damageScale(int n) {
		return 1.0f + 0.08f * Math.max(0, n - 1);
	}

	/** Extra cooldown of a fused skill: 4 seconds per spirit beyond the first. */
	public static int extraCooldown(int n) {
		return 80 * Math.max(0, n - 1);
	}

	/** One element's hit on a target: its status, then any reaction with marks other elements left there. */
	public static void strike(ServerLevel level, ServerPlayer caster, LivingEntity target, Spirit element) {
		if (!target.isAlive()) {
			return;
		}
		status(caster, target, element);
		long now = level.getGameTime();
		Map<Spirit, Long> marks = MARKS.computeIfAbsent(target.getUUID(), u -> new EnumMap<>(Spirit.class));
		marks.values().removeIf(t -> now - t > MARK_TICKS);
		for (Spirit other : new ArrayList<>(marks.keySet())) {
			if (other == element) {
				continue;
			}
			Spirit a = element.ordinal() < other.ordinal() ? element : other;
			Spirit b = a == element ? other : element;
			String key = target.getUUID() + "|" + a.id + "+" + b.id;
			if (READY.getOrDefault(key, 0L) > now) {
				continue;
			}
			READY.put(key, now + REACTION_COOLDOWN);
			react(level, caster, target, a, b);
		}
		marks.put(element, now);
		if (MARKS.size() > 512) {
			MARKS.clear();
			READY.clear();
		}
	}

	private static void status(ServerPlayer caster, LivingEntity target, Spirit element) {
		switch (element) {
			case FIRE -> target.igniteForSeconds(3);
			case LIGHT -> Effects.give(target, "glowing", 0, 60);
			case WATER -> Effects.give(target, "slowness", 0, 60);
			case DEATH -> Effects.give(target, "wither", 0, 60);
			case DARKNESS -> Effects.give(target, "blindness", 0, 40);
			case LIGHTNING -> Effects.give(target, "slowness", 4, 10);
			case ICE -> {
				Effects.give(target, "slowness", 2, 60);
				target.setTicksFrozen(Math.max(target.getTicksFrozen(), 160));
			}
			case BLOOD -> caster.heal(1.0f);
		}
	}

	private static void around(ServerLevel level, ServerPlayer caster, LivingEntity target, double radius, float damage) {
		for (LivingEntity other : SkillHandler.enemiesNear(caster, target.position(), radius)) {
			if (other != target) {
				SkillHandler.hit(level, caster, other, damage);
			}
		}
	}

	private static void pull(ServerPlayer caster, LivingEntity target, double radius, double strength) {
		for (LivingEntity other : SkillHandler.enemiesNear(caster, target.position(), radius)) {
			if (other != target) {
				Vec3 to = target.position().subtract(other.position());
				if (to.lengthSqr() > 0.01) {
					other.setDeltaMovement(other.getDeltaMovement().add(to.normalize().scale(strength)));
					other.hurtMarked = true;
				}
			}
		}
	}

	/** Each of the 28 pairs (a before b in spirit order). */
	private static void react(ServerLevel level, ServerPlayer caster, LivingEntity t, Spirit a, Spirit b) {
		String pair = a.id + "_" + b.id;
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.6, 0);
		switch (pair) {
			case "fire_light" -> { Effects.give(t, "blindness", 0, 40); t.igniteForSeconds(6); SkillHandler.hit(level, caster, t, 1.0f); }
			case "fire_water" -> { around(level, caster, t, 3.0, 1.2f); SkillHandler.hit(level, caster, t, 1.2f); Effects.give(t, "blindness", 0, 30);
				level.sendParticles(ParticleTypes.CLOUD, true, true, at.x, at.y, at.z, 40, 1.5, 1.0, 1.5, 0.05); }
			case "fire_death" -> { t.igniteForSeconds(5); Effects.give(t, "wither", 1, 80);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, true, true, at.x, at.y, at.z, 30, 0.6, 0.8, 0.6, 0.02); }
			case "fire_darkness" -> { t.igniteForSeconds(6); Effects.give(t, "darkness", 0, 80); SkillHandler.hit(level, caster, t, 0.8f); }
			case "fire_lightning" -> { around(level, caster, t, 3.5, 1.4f); SkillHandler.hit(level, caster, t, 1.4f);
				level.sendParticles(ParticleTypes.EXPLOSION, true, true, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0); }
			case "fire_ice" -> { t.setTicksFrozen(0); SkillHandler.hit(level, caster, t, 2.4f);
				level.sendParticles(ParticleTypes.ITEM_SNOWBALL, true, true, at.x, at.y, at.z, 30, 0.5, 0.6, 0.5, 0.2); }
			case "fire_blood" -> { SkillHandler.hit(level, caster, t, 1.2f); caster.heal(3.0f); }
			case "light_water" -> { around(level, caster, t, 6.0, 1.0f);
				level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y, at.z, 30, 2.0, 1.0, 2.0, 0.05); }
			case "light_death" -> { SkillHandler.hit(level, caster, t, t.getType().is(EntityTypeTags.UNDEAD) ? 3.0f : 1.2f); caster.heal(2.0f); }
			case "light_darkness" -> { Effects.give(t, "darkness", 0, 60); Effects.give(t, "weakness", 1, 80); SkillHandler.hit(level, caster, t, 1.6f); }
			case "light_lightning" -> { SkillHandler.hit(level, caster, t, 2.0f);
				level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y + 4, at.z, 60, 0.2, 4.0, 0.2, 0.01); }
			case "light_ice" -> { around(level, caster, t, 4.0, 1.2f);
				level.sendParticles(ParticleTypes.SNOWFLAKE, true, true, at.x, at.y, at.z, 40, 1.5, 1.0, 1.5, 0.1); }
			case "light_blood" -> { caster.heal(4.0f); for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, caster.getBoundingBox().inflate(6),
					p -> p != caster && p.getTeam() != null && p.getTeam() == caster.getTeam())) { ally.heal(3.0f); } }
			case "water_death" -> { t.setDeltaMovement(t.getDeltaMovement().add(0, -1.2, 0)); t.hurtMarked = true; Effects.give(t, "wither", 1, 60); }
			case "water_darkness" -> { pull(caster, t, 6.0, 0.9); Effects.give(t, "darkness", 0, 60); }
			case "water_lightning" -> { for (LivingEntity other : SkillHandler.enemiesNear(caster, t.position(), 8.0)) {
					SkillHandler.hit(level, caster, other, 1.2f);
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, true, other.getX(), other.getY() + 1, other.getZ(), 15, 0.3, 0.5, 0.3, 0.1); } }
			case "water_ice" -> { Effects.give(t, "slowness", 6, 40); Effects.give(t, "mining_fatigue", 2, 40); t.setTicksFrozen(300); }
			case "water_blood" -> { for (LivingEntity other : SkillHandler.enemiesNear(caster, t.position(), 5.0)) { Effects.give(other, "wither", 0, 60); }
				caster.heal(2.0f); }
			case "death_darkness" -> { Effects.give(t, "slowness", 1, 80); Effects.give(t, "weakness", 1, 80); Effects.give(t, "darkness", 0, 60); }
			case "death_lightning" -> { for (LivingEntity other : SkillHandler.enemiesNear(caster, t.position(), 10.0)) {
					if (other.hasEffect(Effects.get("wither"))) { SkillHandler.hit(level, caster, other, 1.6f); } } }
			case "death_ice" -> { Effects.give(t, "wither", 2, 60); Effects.give(t, "slowness", 3, 60); t.setTicksFrozen(240); }
			case "death_blood" -> { SkillHandler.hit(level, caster, t, t.getHealth() < t.getMaxHealth() * 0.2f ? 4.0f : 1.0f); }
			case "darkness_lightning" -> { Effects.give(t, "blindness", 0, 60); around(level, caster, t, 5.0, 1.0f); }
			case "darkness_ice" -> { Effects.give(t, "slowness", 3, 80); t.setTicksFrozen(220); }
			case "darkness_blood" -> { Effects.give(t, "wither", 0, 100); Effects.give(t, "hunger", 2, 100);
				if (t instanceof ServerPlayer victim) { victim.getFoodData().setFoodLevel(Math.min(victim.getFoodData().getFoodLevel(), 4)); } }
			case "lightning_ice" -> { around(level, caster, t, 4.0, 1.4f); SkillHandler.hit(level, caster, t, 1.0f); }
			case "lightning_blood" -> { Effects.give(t, "slowness", 6, 30); Effects.give(t, "weakness", 1, 60); SkillHandler.hit(level, caster, t, 1.0f); }
			case "ice_blood" -> { SkillHandler.hit(level, caster, t, 2.0f); caster.heal(2.0f);
				level.sendParticles(ParticleTypes.ITEM_SNOWBALL, true, true, at.x, at.y, at.z, 25, 0.4, 0.8, 0.4, 0.3); }
			default -> { }
		}
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.6f);
		level.sendParticles(SkillHandler.spiritParticle(a), true, true, at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.05);
		level.sendParticles(SkillHandler.spiritParticle(b), true, true, at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.05);
		caster.displayClientMessage(Component.translatable("fusion.sacredsouls.reaction." + pair).withStyle(ChatFormatting.GOLD), true);
	}

	public static void forget(UUID entity) {
		MARKS.remove(entity);
	}

	static List<Spirit> single(Spirit spirit) {
		List<Spirit> list = new ArrayList<>();
		list.add(spirit);
		return list;
	}
}
