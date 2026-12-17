package com.relicsrituals.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Small helpers to talk to players (chat, titles, action bar, sounds). */
public final class Msg {
    private Msg() {}

    public static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    public static void actionBar(ServerPlayer p, Component c) {
        p.displayClientMessage(c, true);
    }

    public static void chat(ServerPlayer p, Component c) {
        p.sendSystemMessage(c);
    }

    public static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.playNotifySound(s, SoundSource.MASTER, volume, pitch);
    }

    /** 154 -> "02:34" */
    public static String clock(long seconds) {
        if (seconds < 0) seconds = 0;
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
