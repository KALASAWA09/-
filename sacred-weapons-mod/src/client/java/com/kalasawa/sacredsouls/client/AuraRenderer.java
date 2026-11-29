package com.kalasawa.sacredsouls.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;

import com.kalasawa.sacredsouls.SacredSouls;
import com.kalasawa.sacredsouls.network.AuraPayload;

/**
 * Draws the animated guard auras every frame, fixed to whoever wears them: each aura is a rig of parts (wings,
 * feathers, flames, tendrils...) from {@link AuraRigs}, every part on its own looping sway, beat or spin, and the
 * whole aura turning with the wearer's body. The server only says who wears which aura and for how long.
 */
final class AuraRenderer {
	private record Worn(String element, long start, int ticks) {
	}

	private static final Map<Integer, Worn> WORN = new HashMap<>();
	private static final Map<String, ItemStack> STACKS = new HashMap<>();
	/**
	 * One render state per part model. The collector keeps a reference to a state's quads until the frame is drawn,
	 * so a state must never be refilled with another model in the same frame (sharing one state made every part
	 * draw as whichever model was resolved last).
	 */
	private static final Map<String, ItemStackRenderState> STATES = new HashMap<>();
	private static final java.util.Set<String> RESOLVED = new java.util.HashSet<>();
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final int GROW = 12;
	private static final int FADE = 10;

	private AuraRenderer() {
	}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(AuraPayload.TYPE, (payload, context) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.level == null) {
				return;
			}
			if (payload.ticks() <= 0 || !AuraRigs.RIGS.containsKey(payload.element())) {
				WORN.remove(payload.entityId());
			} else {
				WORN.put(payload.entityId(), new Worn(payload.element(), client.level.getGameTime(), payload.ticks()));
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(context -> render(context.matrices(), context.commandQueue(),
				context.worldState().cameraRenderState.pos));
	}

	/** Puts an aura on an entity straight from the client, as the server's packet would (used by the render test). */
	static void show(int entityId, String element, int ticks) {
		Minecraft client = Minecraft.getInstance();
		WORN.put(entityId, new Worn(element, client.level.getGameTime(), ticks));
	}

	private static void render(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || WORN.isEmpty()) {
			if (client.level == null) {
				WORN.clear();
			}
			return;
		}
		RESOLVED.clear();
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		long now = client.level.getGameTime();
		for (Iterator<Map.Entry<Integer, Worn>> it = WORN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Worn> entry = it.next();
			Worn worn = entry.getValue();
			double age = now - worn.start() + partial;
			Entity wearer = client.level.getEntity(entry.getKey());
			if (age > worn.ticks() || wearer == null || !wearer.isAlive()) {
				it.remove();
				continue;
			}
			// Grow in with a little overshoot, fold away at the end.
			double envelope;
			if (age < GROW) {
				double t = age / GROW - 1;
				envelope = 1 + 2.9 * t * t * t + 1.9 * t * t;
			} else if (age > worn.ticks() - FADE) {
				double t = (worn.ticks() - age) / FADE;
				envelope = t * t * (3 - 2 * t);
			} else {
				envelope = 1;
			}
			if (envelope <= 0.01) {
				continue;
			}
			float yaw = wearer instanceof LivingEntity living ? Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) : wearer.getYRot();
			Vec3 at = wearer.getPosition(partial).subtract(camera);
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			// The models' front is their -z side: turn it to where the wearer faces.
			pose.mulPose(Axis.YP.rotation((float) (Math.PI - Math.toRadians(yaw))));
			pose.scale((float) (2 * envelope), (float) (2 * envelope), (float) (2 * envelope));
			pose.translate(0, 1.5f, 0);
			drawRig(pose, collector, worn.element(), (float) (age / 20.0));
			pose.popPose();
		}
	}

	/** Every bone's matrix in model pixels (parents first), then each part drawn through it. */
	private static void drawRig(PoseStack pose, SubmitNodeCollector collector, String element, float seconds) {
		AuraRigs.Bone[] bones = AuraRigs.RIGS.get(element);
		Matrix4f[] world = new Matrix4f[bones.length];
		for (int i = 0; i < bones.length; i++) {
			AuraRigs.Bone bone = bones[i];
			Matrix4f local = local(bone, seconds);
			world[i] = bone.parent() >= 0 ? new Matrix4f(world[bone.parent()]).mul(local) : local;
			if (bone.model() == null) {
				continue;
			}
			ItemStackRenderState state = STATES.computeIfAbsent(bone.model(), id -> new ItemStackRenderState());
			if (RESOLVED.add(bone.model())) {
				// Resolved once a frame, so a resource reload still reaches the aura.
				ItemStack stack = STACKS.computeIfAbsent(bone.model(), id -> {
					ItemStack s = new ItemStack(Items.PAPER);
					s.set(DataComponents.ITEM_MODEL, SacredSouls.id(id));
					return s;
				});
				Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0);
			}
			pose.pushPose();
			// Item space is model pixels / 16, centred on the block: move into pixels, apply the bone, move back.
			pose.translate(-0.5f, -0.5f, -0.5f);
			pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
			pose.mulPose(world[i]);
			pose.scale(16f, 16f, 16f);
			pose.translate(0.5f, 0.5f, 0.5f);
			state.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	private static Matrix4f local(AuraRigs.Bone bone, float t) {
		float[] p = bone.pivot();
		Matrix4f rotation = new Matrix4f();
		float ox = 0, oy = 0, oz = 0, scale = 1;
		for (float[] c : bone.channels()) {
			float w = (float) (2 * Math.PI * c[5] * t + c[6]);
			switch ((int) c[0]) {
				case 0 -> rotate(rotation, c, (float) Math.toRadians(c[4] * Math.sin(w)));
				case 1 -> rotate(rotation, c, (float) Math.toRadians(c[4] * t + c[6]));
				case 2 -> {
					float s = (float) Math.sin(w);
					ox += c[1] * s;
					oy += c[2] * s;
					oz += c[3] * s;
				}
				case 3 -> scale *= 1 + c[4] * (float) Math.sin(w);
				case 4 -> {
					// Carried along the vector again and again, swelling in and out on the way.
					float u = (float) ((c[5] * t + c[6] / (2 * Math.PI)) % 1.0);
					ox += c[1] * u;
					oy += c[2] * u;
					oz += c[3] * u;
					scale *= Math.max(0.001f, (float) Math.sin(Math.PI * u));
				}
				default -> {
				}
			}
		}
		return new Matrix4f().translate(p[0] + ox, p[1] + oy, p[2] + oz).mul(rotation).scale(scale).translate(-p[0], -p[1], -p[2]);
	}

	private static void rotate(Matrix4f m, float[] c, float radians) {
		float len = (float) Math.sqrt(c[1] * c[1] + c[2] * c[2] + c[3] * c[3]);
		if (len > 1.0E-6f) {
			m.rotate(radians, c[1] / len, c[2] / len, c[3] / len);
		}
	}
}
