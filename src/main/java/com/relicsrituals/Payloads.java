package com.relicsrituals.network;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.data.PlayerData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Registers packets and the server-side receivers. Everything received here is validated. */
public final class Payloads {
    private Payloads() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(AbilityRequestPayload.TYPE, AbilityRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SettingsPayload.TYPE, SettingsPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(AbilityRequestPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> RelicsMod.ABILITIES.use(player, payload.slot()));
        });

        ServerPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                PlayerData d = RelicsMod.DATA.get(player.getUUID());
                d.particles = payload.particles();
                d.sounds = payload.sounds();
                d.cooldownNotifications = payload.cooldownNotifications();
                RelicsMod.DATA.markDirty();
            });
        });
    }

    public static void syncSettings(ServerPlayer player) {
        PlayerData d = RelicsMod.DATA.get(player.getUUID());
        ServerPlayNetworking.send(player, new SettingsPayload(d.particles, d.sounds, d.cooldownNotifications));
    }
}
