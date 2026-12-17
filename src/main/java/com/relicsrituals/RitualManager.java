package com.relicsrituals.ritual;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.config.ConfigManager;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.data.RelicEntry;
import com.relicsrituals.relic.RelicType;
import com.relicsrituals.trial.TrialManager;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/** Ritual materials, preparation countdown, protection rules, Hunt phase and results. One Ritual at a time. */
public final class RitualManager {
    private RitualSession active;

    public RitualSession active() {
        return active;
    }

    // =====================================================================================
    // Start
    // =====================================================================================

    /** Player right-clicked a block: is it a configured altar? Returns true if the click was consumed. */
    public boolean tryActivate(ServerPlayer p, BlockPos pos, ServerLevel level) {
        String dim = level.dimension().identifier().toString();
        ConfigManager.RitualLocation loc = null;
        for (ConfigManager.RitualLocation l : RelicsMod.CONFIG.rituals.locations) {
            if (l.configured && l.dimension.equals(dim) && l.x == pos.getX() && l.y == pos.getY() && l.z == pos.getZ()) {
                loc = l;
                break;
            }
        }
        if (loc == null) return false;

        RelicType relic = RelicType.parse(loc.relic);
        if (relic == null) return true;
        PlayerData d = RelicsMod.DATA.get(p.getUUID());

        if (active != null) {
            fail(p, "A Ritual is already in progress.");
            return true;
        }
        if (loc.recovery) {
            if (d.lostRelic == null || !d.lostRelic.equals(relic.name())) {
                fail(p, "This altar recovers the " + RelicsMod.CONFIG.displayName(relic) + " for the player who lost it.");
                return true;
            }
        } else {
            if (d.ownedRelic != null) {
                fail(p, "You already own a Relic.");
                return true;
            }
            if (d.lostRelic != null) {
                fail(p, "You lost your Relic. You must complete a Recovery Ritual.");
                return true;
            }
            if (RelicsMod.CONFIG.rituals.uniquePerServer) {
                for (RelicEntry e : RelicsMod.DATA.relics().values()) {
                    if (!e.test && e.type.equals(relic.name())) {
                        fail(p, "The " + RelicsMod.CONFIG.displayName(relic) + " already has an owner.");
                        return true;
                    }
                }
            }
        }
        if (!RelicsMod.CONFIG.relics.relics.get(relic.name()).enabled) {
            fail(p, "This Relic is disabled.");
            return true;
        }

        // materials
        List<String> missing = new ArrayList<>();
        for (ConfigManager.Material m : loc.materials) {
            Item item = item(m.item);
            if (item == Items.AIR) continue;
            int have = count(p.getInventory(), item);
            if (have < m.count) missing.add(m.count + "x " + m.item.replace("minecraft:", "") + " (you have " + have + ")");
        }
        if (!missing.isEmpty()) {
            Msg.chat(p, Component.literal("Missing Ritual materials:").withStyle(ChatFormatting.RED));
            for (String s : missing) Msg.chat(p, Component.literal(" - " + s).withStyle(ChatFormatting.GRAY));
            return true;
        }
        List<String> consumed = new ArrayList<>();
        for (ConfigManager.Material m : loc.materials) {
            Item item = item(m.item);
            if (item == Items.AIR) continue;
            remove(p.getInventory(), item, m.count);
            consumed.add(m.item + ":" + m.count);
        }
        start(p, relic, loc.recovery, false, pos, level, loc.id, consumed);
        return true;
    }

    /** Admin test Ritual at the target player's position. */
    public boolean startTest(ServerPlayer target, RelicType relic) {
        if (active != null) return false;
        start(target, relic, false, true, target.blockPosition(), (ServerLevel) target.level(), "TEST", new ArrayList<>());
        return true;
    }

    private void start(ServerPlayer init, RelicType relic, boolean recovery, boolean test, BlockPos altar,
                       ServerLevel level, String locId, List<String> consumed) {
        MinecraftServer server = level.getServer();
        ConfigManager.RitualsCfg cfg = RelicsMod.CONFIG.rituals;
        ConfigManager.TrialSetting setting = RelicsMod.CONFIG.trialSetting(relic, recovery);

        RitualSession s = new RitualSession();
        s.initiator = init.getUUID();
        s.initiatorName = init.getName().getString();
        s.locationId = locId;
        s.relic = relic;
        s.recovery = recovery;
        s.test = test;
        s.dimension = level.dimension();
        s.altar = altar;
        s.consumed = consumed;
        s.huntSeconds = setting.huntSeconds;
        s.prepEndTick = server.getTickCount() + cfg.prepSeconds * 20L;
        active = s;

        // players near the altar when the Ritual starts get the opposing Trial
        Vec3 center = Vec3.atCenterOf(altar);
        double r = cfg.activationRadius;
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == init || !p.isAlive() || p.isSpectator()) continue;
            if (!p.level().dimension().equals(level.dimension())) continue;
            if (p.distanceToSqr(center) <= r * r) near.add(p);
        }
        RelicsMod.TRIALS.assign(s, near, setting);

        // server-wide announcement
        String coords = "X: " + altar.getX() + " / Y: " + altar.getY() + " / Z: " + altar.getZ();
        String prep = Msg.clock(cfg.prepSeconds);
        Component header = Component.literal("A RITUAL HAS BEEN ACTIVATED!").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Msg.chat(p, header);
            Msg.chat(p, Component.literal("Initiator: " + s.initiatorName).withStyle(ChatFormatting.GOLD));
            Msg.chat(p, Component.literal("Location: " + coords).withStyle(ChatFormatting.GOLD));
            Msg.chat(p, Component.literal("Preparation: " + prep).withStyle(ChatFormatting.GOLD));
            Msg.chat(p, Component.literal("A Ritual Hunt is starting.").withStyle(ChatFormatting.RED));
            Msg.title(p, Component.literal("RITUAL ACTIVATED").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                    Component.literal(s.initiatorName + " - " + prep));
            Msg.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 0.8f);
        }
        // private objectives
        sendObjective(server, init.getUUID());
        for (ServerPlayer p : near) sendObjective(server, p.getUUID());

        RelicsMod.DISCORD.send("**NEW RITUAL DETECTED**\n\nA player has activated a Ritual!\n\n"
                + "Initiator: " + s.initiatorName + "\nCoordinates: " + coords + "\nTime remaining: " + prep
                + "\n\nAll players have received their assigned Trials.");
    }

    private void sendObjective(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        Component text = RelicsMod.TRIALS.objectiveText(id);
        if (p == null || text == null) return;
        Msg.title(p, text.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD), Component.literal("Only counts once the Hunt begins."));
        Msg.chat(p, text.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    // =====================================================================================
    // Tick (once per second)
    // =====================================================================================

    public void tick(MinecraftServer server) {
        RitualSession s = active;
        if (s == null) return;
        long now = server.getTickCount();
        ServerPlayer init = server.getPlayerList().getPlayer(s.initiator);

        if (s.phase == RitualSession.Phase.PREPARATION) {
            if (init == null) { end(server, false, "The initiator left the server.", false); return; }
            Vec3 c = Vec3.atCenterOf(s.altar);
            if (!init.level().dimension().equals(s.dimension)
                    || init.distanceToSqr(c) > RelicsMod.CONFIG.rituals.protectRadius * RelicsMod.CONFIG.rituals.protectRadius) {
                end(server, false, s.initiatorName + " left the Ritual area. The Ritual failed.", false);
                return;
            }
            long left = Math.max(0, (s.prepEndTick - now) / 20);
            Component bar = Component.literal("Ritual preparation: " + Msg.clock(left)).withStyle(ChatFormatting.LIGHT_PURPLE);
            Msg.actionBar(init, bar);
            for (UUID id : s.participants) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) Msg.actionBar(p, bar);
            }
            for (int mark : new int[]{60, 30, 10}) {
                if (left <= mark && s.announced.add(mark)) {
                    broadcast(server, Component.literal("Ritual of " + s.initiatorName + ": " + mark + " seconds before the Hunt!").withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            if (now >= s.prepEndTick) startHunt(server, s, now);
        } else {
            if (init == null) { end(server, false, "The initiator left the server.", false); return; }
            long left = Math.max(0, (s.huntEndTick - now) / 20);
            Component bar = Component.literal("Ritual Hunt: " + Msg.clock(left)).withStyle(ChatFormatting.RED);
            Msg.actionBar(init, bar);
            for (UUID id : s.participants) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) Msg.actionBar(p, bar);
            }
            if (now >= s.huntEndTick) {
                TrialManager.Outcome o = RelicsMod.TRIALS.onTimeUp(s, server);
                if (o == TrialManager.Outcome.INITIATOR_WON) end(server, true, null, false);
                else end(server, false, "Time ran out. The Ritual failed.", false);
            }
        }
    }

    private void startHunt(MinecraftServer server, RitualSession s, long now) {
        s.phase = RitualSession.Phase.HUNT;
        s.huntEndTick = now + s.huntSeconds * 20L;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Msg.title(p, Component.literal("THE HUNT BEGINS").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Ritual of " + s.initiatorName));
            Msg.sound(p, SoundEvents.WITHER_SPAWN, 0.6f, 1.0f);
        }
        sendObjective(server, s.initiator);
        for (UUID id : s.participants) sendObjective(server, id);
        RelicsMod.DISCORD.send("**THE RITUAL HUNT HAS BEGUN**\nInitiator: " + s.initiatorName
                + "\nCoordinates: X: " + s.altar.getX() + " / Y: " + s.altar.getY() + " / Z: " + s.altar.getZ());
    }

    // =====================================================================================
    // Events
    // =====================================================================================

    /** AFTER_DEATH for players. killer may be null. */
    public void onPlayerDeath(ServerPlayer victim, ServerPlayer killer) {
        RitualSession s = active;
        if (s == null) return;
        MinecraftServer server = ((ServerLevel) victim.level()).getServer();
        boolean isInit = victim.getUUID().equals(s.initiator);

        if (s.phase == RitualSession.Phase.PREPARATION) {
            if (isInit) end(server, false, s.initiatorName + " died during the preparation. The Ritual failed.", false);
            return;
        }
        TrialManager.Outcome o;
        if (isInit && killer == null) o = RelicsMod.TRIALS.onInitiatorDied(s, server);
        else o = RelicsMod.TRIALS.onKill(s, killer, victim, server);

        if (o == TrialManager.Outcome.INITIATOR_WON) end(server, true, null, false);
        else if (o == TrialManager.Outcome.INITIATOR_LOST) {
            end(server, false, s.initiatorName + " was defeated. The Ritual failed.", false);
        }
    }

    public void onDisconnect(ServerPlayer p) {
        RitualSession s = active;
        if (s == null) return;
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        if (p.getUUID().equals(s.initiator)) {
            end(server, false, s.initiatorName + " disconnected. The Ritual failed.", false);
        } else if (s.participants.contains(p.getUUID()) && s.phase == RitualSession.Phase.HUNT) {
            RelicsMod.TRIALS.onTargetLeft(s, p.getUUID(), server);
        }
    }

    // =====================================================================================
    // End
    // =====================================================================================

    /** Admin cancel / server stop: materials are refunded. */
    public boolean cancel(MinecraftServer server, String reason) {
        if (active == null) return false;
        end(server, false, reason, true);
        return true;
    }

    public void shutdown(MinecraftServer server) {
        if (active != null) end(server, false, "The server is restarting. The Ritual was cancelled.", true);
    }

    private void end(MinecraftServer server, boolean success, String reason, boolean refund) {
        RitualSession s = active;
        if (s == null) return;
        active = null;
        RelicsMod.TRIALS.clear();

        ServerPlayer init = server.getPlayerList().getPlayer(s.initiator);
        PlayerData d = RelicsMod.DATA.get(s.initiator);

        if (success && init != null) {
            RelicsMod.RELICS.grant(init, s.relic, s.test);
            if (!s.test) d.ritualsCompleted++;
            Component msg = Component.literal("RITUAL COMPLETE: " + s.initiatorName + " obtained the "
                    + RelicsMod.CONFIG.displayName(s.relic) + (s.test ? " (test)" : "") + "!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
            broadcast(server, msg);
            Msg.title(init, Component.literal("RELIC OBTAINED").withStyle(s.relic.color, ChatFormatting.BOLD),
                    Component.literal(RelicsMod.CONFIG.displayName(s.relic)));
            RelicsMod.DISCORD.send("**RITUAL COMPLETE**\n" + s.initiatorName + " completed the Ritual.");
        } else {
            if (!s.test) d.ritualsFailed++;
            broadcast(server, Component.literal("RITUAL FAILED: " + reason).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            RelicsMod.DISCORD.send("**RITUAL FAILED**\n" + s.initiatorName + "'s Ritual has ended.");
            if (refund) {
                d.pendingItems.addAll(s.consumed);
                if (init != null) deliverPending(init);
            }
        }
        RelicsMod.DATA.markDirty();
    }

    private void broadcast(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }

    private void fail(ServerPlayer p, String msg) {
        Msg.actionBar(p, Component.literal(msg).withStyle(ChatFormatting.RED));
        Msg.chat(p, Component.literal(msg).withStyle(ChatFormatting.RED));
    }

    // =====================================================================================
    // Items
    // =====================================================================================

    private static Item item(String id) {
        try {
            return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
        } catch (Exception e) {
            return Items.AIR;
        }
    }

    private static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    private static void remove(Inventory inv, Item item, int amount) {
        for (int i = 0; i < inv.getContainerSize() && amount > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(amount, s.getCount());
                s.shrink(take);
                amount -= take;
            }
        }
    }

    /** Gives refunded materials ("minecraft:diamond:8"). Called on join and after cancels. */
    public void deliverPending(ServerPlayer p) {
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        if (d.pendingItems.isEmpty()) return;
        Iterator<String> it = d.pendingItems.iterator();
        while (it.hasNext()) {
            String entry = it.next();
            int cut = entry.lastIndexOf(':');
            if (cut > 0) {
                try {
                    Item item = item(entry.substring(0, cut));
                    int amount = Integer.parseInt(entry.substring(cut + 1));
                    while (amount > 0 && item != Items.AIR) {
                        int n = Math.min(amount, item.getDefaultMaxStackSize());
                        ItemStack stack = new ItemStack(item, n);
                        if (!p.getInventory().add(stack)) p.drop(stack, false);
                        amount -= n;
                    }
                } catch (Exception ignored) {
                }
            }
            it.remove();
        }
        Msg.chat(p, Component.literal("Your Ritual materials were returned.").withStyle(ChatFormatting.GREEN));
        RelicsMod.DATA.markDirty();
    }
}
