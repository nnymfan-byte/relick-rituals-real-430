package com.relicsrituals.network;

import com.relicsrituals.RelicsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: "the player pressed ability key 0 (primary) or 1 (secondary)". */
public record AbilityRequestPayload(int slot) implements CustomPacketPayload {
    public static final Type<AbilityRequestPayload> TYPE = new Type<>(RelicsMod.id("ability_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AbilityRequestPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, AbilityRequestPayload::slot, AbilityRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
