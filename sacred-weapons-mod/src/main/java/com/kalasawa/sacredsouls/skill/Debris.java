package com.kalasawa.sacredsouls.skill;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.kalasawa.sacredsouls.mixin.FallingBlockEntityAccessor;

/**
 * Flying copies of blocks a skill tore up: thrown out by the Spirit King's blast, or dragged into the darkness
 * spirit's hole. They are only for show: they never land as blocks, never drop items and vanish within a few seconds.
 */
public final class Debris {
	/** Never more than this many in the air at once, to spare the clients. */
	private static final int CAP = 220;
	private static final String TAG = "sacredsouls_debris";

	private static final class Piece {
		final FallingBlockEntity entity;
		final Vec3 sink;
		int life;

		Piece(FallingBlockEntity entity, Vec3 sink, int life) {
			this.entity = entity;
			this.sink = sink;
			this.life = life;
		}
	}

	private static final List<Piece> PIECES = new ArrayList<>();

	private Debris() {
	}

	public static boolean full() {
		return PIECES.size() >= CAP;
	}

	/** Throws a copy of a block from where it stood, falling under gravity, gone when it lands. */
	public static void throwBlock(ServerLevel level, BlockPos pos, BlockState state, Vec3 velocity, int life) {
		throwBlock(level, Vec3.atBottomCenterOf(pos), state, velocity, life);
	}

	public static void throwBlock(ServerLevel level, Vec3 at, BlockState state, Vec3 velocity, int life) {
		FallingBlockEntity entity = spawn(level, at, state, velocity);
		if (entity != null) {
			PIECES.add(new Piece(entity, null, life));
			level.addFreshEntity(entity);
		}
	}

	/** Pulls a copy of a block into a point in the air, spinning in, gone when it gets there. */
	public static void suck(ServerLevel level, BlockPos pos, BlockState state, Vec3 sink, int life) {
		FallingBlockEntity entity = spawn(level, Vec3.atBottomCenterOf(pos), state, Vec3.ZERO);
		if (entity != null) {
			entity.setNoGravity(true);
			PIECES.add(new Piece(entity, sink, life));
			level.addFreshEntity(entity);
		}
	}

	private static FallingBlockEntity spawn(ServerLevel level, Vec3 at, BlockState state, Vec3 velocity) {
		if (full() || state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
			return null;
		}
		FallingBlockEntity entity = EntityType.FALLING_BLOCK.create(level, EntitySpawnReason.TRIGGERED);
		if (entity == null) {
			return null;
		}
		((FallingBlockEntityAccessor) entity).sacredsouls$setBlockState(state);
		entity.setPos(at.x, at.y, at.z);
		entity.setStartPos(BlockPos.containing(at));
		entity.setDeltaMovement(velocity);
		entity.disableDrop();
		entity.addTag(TAG);
		return entity;
	}

	public static void tick() {
		for (Iterator<Piece> it = PIECES.iterator(); it.hasNext();) {
			Piece piece = it.next();
			FallingBlockEntity entity = piece.entity;
			if (entity.isRemoved()) {
				it.remove();
				continue;
			}
			ServerLevel level = (ServerLevel) entity.level();
			piece.life--;
			if (piece.sink != null) {
				Vec3 in = piece.sink.subtract(entity.position());
				double d = in.length();
				if (d < 1.2 || piece.life <= 0) {
					level.sendParticles(ParticleTypes.REVERSE_PORTAL, entity.getX(), entity.getY() + 0.5, entity.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
					entity.discard();
					it.remove();
					continue;
				}
				// Faster the closer it gets, and curling round the way the disk turns.
				Vec3 dir = in.normalize();
				Vec3 swirl = new Vec3(-dir.z, 0, dir.x).scale(0.35);
				double speed = Math.min(1.4, 0.25 + 3.0 / d);
				entity.setDeltaMovement(dir.add(swirl).normalize().scale(speed));
				entity.hurtMarked = true;
			} else if (piece.life <= 0 || entity.onGround()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, entity.getBlockState()), entity.getX(), entity.getY() + 0.5,
						entity.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
				entity.discard();
				it.remove();
			}
		}
	}

	/** A piece left over from a restart or an unloaded chunk, which nothing is steering or clearing any more. */
	public static boolean isStray(net.minecraft.world.entity.Entity entity) {
		return entity.getTags().contains(TAG) && PIECES.stream().noneMatch(p -> p.entity == entity);
	}
}
