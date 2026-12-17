package com.relicsrituals.network;

import com.relicsrituals.RelicsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Used both ways: client -> server (player changed settings) and server -> client (sync on join). */
public record SettingsPayload(boolean particles, boolean sounds, boolean cooldownNotifications) implements CustomPacketPayload {
    public static final Type<SettingsPayload> TYPE = new Type<>(RelicsMod.id("settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SettingsPayload::particles,
            ByteBufCodecs.BOOL, SettingsPayload::sounds,
            ByteBufCodecs.BOOL, SettingsPayload::cooldownNotifications,
            SettingsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
