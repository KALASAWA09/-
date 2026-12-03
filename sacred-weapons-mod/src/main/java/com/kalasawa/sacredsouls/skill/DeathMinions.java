package com.kalasawa.sacredsouls.skill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import com.kalasawa.sacredsouls.mixin.MobAccessor;

/**
 * The death spirit's skill raises one wither skeleton for every enemy it struck, up to seven. Each one wears a copy
 * of its victim's weapon and armor, fights only the caster's enemies, never drops anything and crumbles to soul dust
 * when its time is up or it falls.
 */
public final class DeathMinions {
	public static final int MAX = 7;
	private static final int LIFETIME = 30 * 20;
	private static final String TAG = "sacredsouls_minion";
	public static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
			EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** A raised skeleton; the Reaper's thralls (reaper = true) are counted apart from the death skill's. */
	private record Minion(Mob mob, ServerPlayer owner, long until, boolean reaper) {
	}

	/** ยมทูต: thralls last ten minutes, five at most per Reaper. */
	public static final int REAPER_MAX = 5;
	private static final int REAPER_LIFETIME = 10 * 60 * 20;

	private static final List<Minion> MINIONS = new ArrayList<>();

	private DeathMinions() {
	}

	public static void register() {
		// A fallen minion turns to soul dust instead of dying: no loot, no copied gear, no wither skulls.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity.getTags().contains(TAG)) {
				crumble(entity);
				return false;
			}
			return true;
		});
		// Minions never hurt the one who raised them.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			Entity attacker = source.getEntity();
			return !(attacker != null && attacker.getTags().contains(TAG) && ownerOf(attacker) == entity);
		});
		// Left over from a restart: they were bound to a cast that no longer exists.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if ((entity.getTags().contains(TAG) && MINIONS.stream().noneMatch(m -> m.mob == entity)) || Debris.isStray(entity)) {
				entity.discard();
			}
		});
	}

	private static ServerPlayer ownerOf(Entity mob) {
		for (Minion minion : MINIONS) {
			if (minion.mob == mob) {
				return minion.owner;
			}
		}
		return null;
	}

	public static boolean isMinionOf(Entity entity, ServerPlayer player) {
		return entity.getTags().contains(TAG) && ownerOf(entity) == player;
	}

	/** Raises a minion beside each victim (seven at most), dressed in a copy of that victim's gear. */
	public static int raise(ServerLevel level, ServerPlayer owner, List<LivingEntity> victims) {
		int raised = 0;
		for (LivingEntity victim : victims) {
			if (raised >= MAX) {
				break;
			}
			ItemStack[] gear = new ItemStack[SLOTS.length];
			for (int k = 0; k < SLOTS.length; k++) {
				gear[k] = victim.getItemBySlot(SLOTS[k]).copy();
			}
			if (spawn(level, owner, victim.position(), gear, victim.isAlive() ? victim : null, LIFETIME, false) == null) {
				continue;
			}
			raised++;
		}
		if (raised > 0) {
			level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.PLAYERS, 2.0f, 0.6f);
			level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.5f, 0.7f);
		}
		return raised;
	}

	/**
	 * ยมทูต: a Wither Skeleton rises where a slain player fell, in copies of their armor and weapon, and fights for
	 * the Reaper for ten minutes. A sixth sends the oldest away.
	 */
	public static void raiseThrall(ServerLevel level, ServerPlayer owner, Vec3 at, ItemStack[] gear) {
		List<Minion> mine = MINIONS.stream().filter(m -> m.reaper && m.owner == owner).toList();
		for (int k = 0; k <= mine.size() - REAPER_MAX; k++) {
			crumble(mine.get(k).mob);
			MINIONS.remove(mine.get(k));
		}
		if (spawn(level, owner, at, gear, null, REAPER_LIFETIME, true) != null) {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.PLAYERS, 2.0f, 0.5f);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.5f, 0.6f);
		}
	}

	private static Mob spawn(ServerLevel level, ServerPlayer owner, Vec3 at, ItemStack[] gear, LivingEntity target, int lifetime, boolean reaper) {
		Mob mob = EntityType.WITHER_SKELETON.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (mob == null) {
			return null;
		}
		double a = level.random.nextDouble() * Math.PI * 2;
		double off = reaper ? 0.0 : 1.5;
		mob.setPos(at.x + Math.cos(a) * off, at.y, at.z + Math.sin(a) * off);
		mob.setYRot((float) Math.toDegrees(a));
		for (int k = 0; k < SLOTS.length; k++) {
			mob.setItemSlot(SLOTS[k], gear[k] == null ? ItemStack.EMPTY : gear[k]);
			mob.setDropChance(SLOTS[k], 0.0f);
		}
		if (mob.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
		}
		mob.addTag(TAG);
		mob.setPersistenceRequired();
		mob.setCustomName(com.kalasawa.sacredsouls.soul.SoulManager.msg("death_minion", owner.getName())
				.withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
		// Only we pick its targets: no turning on the caster.
		((MobAccessor) mob).sacredsouls$targetSelector().removeAllGoals(goal -> true);
		if (target != null) {
			mob.setTarget(target);
		}
		// Listed before it joins the world: joining fires the load check, which drops unlisted minions.
		MINIONS.add(new Minion(mob, owner, level.getGameTime() + lifetime, reaper));
		level.addFreshEntity(mob);
		level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 1, mob.getZ(), 25, 0.4, 0.8, 0.4, 0.05);
		level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY() + 0.2, mob.getZ(), 10, 0.5, 0.1, 0.5, 0.02);
		return mob;
	}

	/** Each tick: keep every minion on one of its caster's enemies, and send the expired ones away. */
	public static void tick(BiPredicate<ServerPlayer, Entity> isEnemy) {
		for (Iterator<Minion> it = MINIONS.iterator(); it.hasNext();) {
			Minion minion = it.next();
			Mob mob = minion.mob;
			if (mob.isRemoved()) {
				it.remove();
				continue;
			}
			ServerLevel level = (ServerLevel) mob.level();
			if (level.getGameTime() >= minion.until || minion.owner.isRemoved() || !minion.owner.isAlive()
					|| minion.owner.level() != level) {
				crumble(mob);
				it.remove();
				continue;
			}
			LivingEntity target = mob.getTarget();
			if (target == null || !target.isAlive() || !isEnemy.test(minion.owner, target) || isMinionOf(target, minion.owner)) {
				LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(mob.position(), 32, 16, 32),
								e -> isEnemy.test(minion.owner, e) && !isMinionOf(e, minion.owner))
						.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(mob))).orElse(null);
				mob.setTarget(next);
				if (next == null && mob.distanceToSqr(minion.owner) > 36) {
					mob.getNavigation().moveTo(minion.owner, 1.2);
				}
			}
		}
	}

	public static void dismissAll(UUID owner) {
		for (Iterator<Minion> it = MINIONS.iterator(); it.hasNext();) {
			Minion minion = it.next();
			if (minion.owner.getUUID().equals(owner)) {
				crumble(minion.mob);
				it.remove();
			}
		}
	}

	private static void crumble(Entity mob) {
		if (mob.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 1, mob.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1, mob.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
			level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1.0f, 0.8f);
		}
		mob.discard();
	}
}
