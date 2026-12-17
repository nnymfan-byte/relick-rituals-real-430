package com.relicsrituals.client;

import com.relicsrituals.network.SettingsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

/** /settings screen: toggles are sent to the server; key rebinding opens Minecraft's Controls screen. */
public class SettingsScreen extends Screen {
    private final Screen parent;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Relics & Rituals - Settings"));
        this.parent = parent;
    }

    private static Component label(String name, boolean on) {
        return Component.literal(name + ": " + (on ? "ON" : "OFF"));
    }

    private void send() {
        ClientPlayNetworking.send(new SettingsPayload(
                ClientSettings.particles, ClientSettings.sounds, ClientSettings.cooldownNotifications));
    }

    @Override
    protected void init() {
        int w = 220;
        int x = this.width / 2 - w / 2;
        int y = this.height / 2 - 70;

        Button header = Button.builder(this.title, b -> {}).bounds(x, y, w, 20).build();
        header.active = false;
        addRenderableWidget(header);

        addRenderableWidget(Button.builder(label("Ability particles", ClientSettings.particles), b -> {
            ClientSettings.particles = !ClientSettings.particles;
            b.setMessage(label("Ability particles", ClientSettings.particles));
            send();
        }).bounds(x, y + 28, w, 20).build());

        addRenderableWidget(Button.builder(label("Ability sounds", ClientSettings.sounds), b -> {
            ClientSettings.sounds = !ClientSettings.sounds;
            b.setMessage(label("Ability sounds", ClientSettings.sounds));
            send();
        }).bounds(x, y + 52, w, 20).build());

        addRenderableWidget(Button.builder(label("Cooldown notifications", ClientSettings.cooldownNotifications), b -> {
            ClientSettings.cooldownNotifications = !ClientSettings.cooldownNotifications;
            b.setMessage(label("Cooldown notifications", ClientSettings.cooldownNotifications));
            send();
        }).bounds(x, y + 76, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Change ability keybinds..."),
                b -> this.minecraft.setScreen(new KeyBindsScreen(this, this.minecraft.options)))
                .bounds(x, y + 104, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x, y + 132, w, 20).build());
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
