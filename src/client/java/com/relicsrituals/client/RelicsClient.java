package com.relicsrituals.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.relicsrituals.RelicsMod;
import com.relicsrituals.network.AbilityRequestPayload;
import com.relicsrituals.network.SettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Client side: keybinds (rebindable in Options > Controls or via /settings), request packets,
 * and the /settings screen. The client only SENDS requests; the server validates everything.
 */
public class RelicsClient implements ClientModInitializer {
    // Default keys. Spec said R and F, but F is Minecraft's "swap hands" key (it would swap the Relic out
    // of the offhand), so the secondary default is G. Change GLFW_KEY_G below if you prefer.
    private static final int DEFAULT_PRIMARY = GLFW.GLFW_KEY_R;
    private static final int DEFAULT_SECONDARY = GLFW.GLFW_KEY_G;

    private static KeyMapping primary;
    private static KeyMapping secondary;
    private static boolean openSettings;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(RelicsMod.id("relics"));
        primary = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.relics.primary", InputConstants.Type.KEYSYM, DEFAULT_PRIMARY, category));
        secondary = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.relics.secondary", InputConstants.Type.KEYSYM, DEFAULT_SECONDARY, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (primary.consumeClick()) ClientPlayNetworking.send(new AbilityRequestPayload(0));
            while (secondary.consumeClick()) ClientPlayNetworking.send(new AbilityRequestPayload(1));
            if (openSettings && client.screen == null) {
                openSettings = false;
                client.setScreen(new SettingsScreen(null));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> {
            ClientSettings.particles = payload.particles();
            ClientSettings.sounds = payload.sounds();
            ClientSettings.cooldownNotifications = payload.cooldownNotifications();
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("settings").executes(ctx -> {
                    openSettings = true; // opened on the next tick, after the chat screen closes
                    return 1;
                })));

        RelicsMod.LOGGER.info("Relics & Rituals client side loaded");
    }
}
