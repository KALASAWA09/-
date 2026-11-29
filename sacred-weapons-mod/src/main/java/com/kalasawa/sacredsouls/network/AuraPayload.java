package com.kalasawa.sacredsouls.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kalasawa.sacredsouls.SacredSouls;

/**
 * Server to client: an entity wears a guard aura of this element for so many ticks (0 takes it off). The client
 * draws the animated aura itself every frame, fixed to the wearer, so it moves smoothly with them.
 */
public record AuraPayload(int entityId, String element, int ticks) implements CustomPacketPayload {
	public static final Type<AuraPayload> TYPE = new Type<>(SacredSouls.id("aura"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AuraPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AuraPayload::entityId,
			ByteBufCodecs.STRING_UTF8, AuraPayload::element,
			ByteBufCodecs.VAR_INT, AuraPayload::ticks,
			AuraPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
