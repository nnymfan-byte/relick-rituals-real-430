package com.relicsrituals.ability;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Iterator;
import java.util.Map;

/** Per-player, per-ability cooldowns. Stored as wall-clock timestamps so they survive restarts. */
public final class CooldownManager {

    public long remainingMs(PlayerData d, AbilityId id) {
        Long ready = d.cooldowns.get(id.name());
        if (ready == null) return 0;
        return Math.max(0, ready - System.currentTimeMillis());
    }

    public void start(PlayerData d, AbilityId id) {
        long ms = Math.round(RelicsMod.CONFIG.cooldownSeconds(id) * 1000.0);
        d.cooldowns.put(id.name(), System.currentTimeMillis() + ms);
        RelicsMod.DATA.markDirty();
    }

    /** Sets the remaining cooldown (admin). 0 = ready. */
    public void setRemaining(PlayerData d, AbilityId id, double seconds) {
        if (seconds <= 0) d.cooldowns.remove(id.name());
        else d.cooldowns.put(id.name(), System.currentTimeMillis() + Math.round(seconds * 1000.0));
        RelicsMod.DATA.markDirty();
    }

    public void resetAll(PlayerData d) {
        d.cooldowns.clear();
        RelicsMod.DATA.markDirty();
    }

    /** Sends "X is ready!" notifications and cleans expired entries. */
    public void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerData d = RelicsMod.DATA.get(p.getUUID());
            if (d.cooldowns.isEmpty()) continue;
            Iterator<Map.Entry<String, Long>> it = d.cooldowns.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (now >= e.getValue()) {
                    it.remove();
                    RelicsMod.DATA.markDirty();
                    AbilityId id = AbilityId.parse(e.getKey());
                    if (id != null && d.cooldownNotifications) {
                        Msg.actionBar(p, Component.literal(id.displayName + " is ready!").withStyle(ChatFormatting.GREEN));
                    }
                }
            }
        }
    }
}
