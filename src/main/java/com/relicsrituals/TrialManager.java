package com.relicsrituals.trial;

import com.relicsrituals.RelicsMod;
import com.relicsrituals.config.ConfigManager;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.ritual.RitualSession;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Assigns opposing Trials for a Ritual and tracks PvP kills. Works on the single active Ritual. */
public final class TrialManager {
    public enum Outcome { NONE, INITIATOR_WON, INITIATOR_LOST }

    private final List<Trial> trials = new ArrayList<>();
    private final Random random = new Random();

    public void clear() {
        trials.clear();
    }

    private Trial of(UUID id) {
        for (Trial t : trials) if (t.owner.equals(id)) return t;
        return null;
    }

    /** Called when the Ritual starts. Players who got a Trial = exactly the ones near the altar. */
    public void assign(RitualSession s, List<ServerPlayer> participants, ConfigManager.TrialSetting setting) {
        trials.clear();
        TrialType type;
        try {
            type = TrialType.valueOf(setting.type);
        } catch (Exception e) {
            type = TrialType.KILL_PLAYER;
        }
        if (type == TrialType.KILL_INITIATOR) type = TrialType.SURVIVE;
        if (participants.isEmpty() && type != TrialType.SURVIVE) type = TrialType.SURVIVE; // nobody to hunt

        Trial mine = new Trial(s.initiator, type);
        if (type == TrialType.KILL_PLAYER) {
            ServerPlayer target = participants.get(random.nextInt(participants.size()));
            mine.target = target.getUUID();
            mine.targetName = target.getName().getString();
        } else if (type == TrialType.KILL_MULTIPLE) {
            mine.required = Math.max(1, Math.min(setting.kills, participants.size()));
        }
        trials.add(mine);

        for (ServerPlayer p : participants) {
            Trial t = new Trial(p.getUUID(), TrialType.KILL_INITIATOR);
            t.target = s.initiator;
            t.targetName = s.initiatorName;
            trials.add(t);
        }
        s.participants.clear();
        for (ServerPlayer p : participants) s.participants.add(p.getUUID());
    }

    public Component objectiveText(UUID player) {
        Trial t = of(player);
        if (t == null) return null;
        return switch (t.type) {
            case KILL_PLAYER, KILL_INITIATOR -> Component.literal("OBJECTIVE: KILL " + t.targetName.toUpperCase());
            case KILL_MULTIPLE -> Component.literal("OBJECTIVE: KILL " + t.required + " OF THE HUNTERS");
            case SURVIVE -> Component.literal("OBJECTIVE: SURVIVE THE HUNT");
        };
    }

    public boolean hasTrial(UUID id) {
        return of(id) != null;
    }

    /** A player killed another player while the Hunt is running. */
    public Outcome onKill(RitualSession s, ServerPlayer killer, ServerPlayer victim, MinecraftServer server) {
        Trial mine = of(s.initiator);
        if (mine == null || mine.status != Trial.Status.ACTIVE) return Outcome.NONE;

        // a hunter killed the initiator
        if (victim.getUUID().equals(s.initiator)) {
            Trial kt = killer == null ? null : of(killer.getUUID());
            if (kt != null && kt.type == TrialType.KILL_INITIATOR && kt.status == Trial.Status.ACTIVE) {
                finish(kt, true, server, null);
                failOthers(kt, server, killer.getName().getString() + " killed the initiator.");
            }
            mine.status = Trial.Status.FAILED;
            return Outcome.INITIATOR_LOST;
        }

        // the initiator killed someone
        if (killer != null && killer.getUUID().equals(s.initiator) && s.participants.contains(victim.getUUID())) {
            if (mine.type == TrialType.KILL_PLAYER && victim.getUUID().equals(mine.target)) {
                return initiatorWins(s, mine, server);
            }
            if (mine.type == TrialType.KILL_MULTIPLE) {
                mine.progress++;
                ServerPlayer init = server.getPlayerList().getPlayer(s.initiator);
                if (init != null) {
                    Msg.actionBar(init, Component.literal("Trial progress: " + mine.progress + "/" + mine.required).withStyle(ChatFormatting.GOLD));
                }
                if (mine.progress >= mine.required) return initiatorWins(s, mine, server);
            }
            return Outcome.NONE;
        }

        // the assigned target died to someone else: give the initiator a new target
        if (mine.type == TrialType.KILL_PLAYER && victim.getUUID().equals(mine.target)) {
            reassign(s, mine, server);
        }
        return Outcome.NONE;
    }

    /** The initiator died without a hunter's kill (fall, lava, mob...). */
    public Outcome onInitiatorDied(RitualSession s, MinecraftServer server) {
        Trial mine = of(s.initiator);
        if (mine == null || mine.status != Trial.Status.ACTIVE) return Outcome.NONE;
        mine.status = Trial.Status.FAILED;
        failOthers(mine, server, "The initiator died.");
        return Outcome.INITIATOR_LOST;
    }

    /** A target who left or died by other means is replaced. */
    public void onTargetLeft(RitualSession s, UUID leftId, MinecraftServer server) {
        Trial mine = of(s.initiator);
        if (mine != null && mine.status == Trial.Status.ACTIVE && mine.type == TrialType.KILL_PLAYER && leftId.equals(mine.target)) {
            reassign(s, mine, server);
        }
        Trial t = of(leftId);
        if (t != null && t.status == Trial.Status.ACTIVE && !leftId.equals(s.initiator)) {
            t.status = Trial.Status.FAILED;
            PlayerData d = RelicsMod.DATA.get(leftId);
            d.trialsFailed++;
            RelicsMod.DATA.markDirty();
        }
    }

    private void reassign(RitualSession s, Trial mine, MinecraftServer server) {
        List<ServerPlayer> alive = new ArrayList<>();
        for (UUID id : s.participants) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && p.isAlive() && !id.equals(mine.target)) alive.add(p);
        }
        ServerPlayer init = server.getPlayerList().getPlayer(s.initiator);
        if (alive.isEmpty()) {
            mine.type = TrialType.SURVIVE;
            mine.target = null;
            if (init != null) Msg.chat(init, Component.literal("Your target is gone. New OBJECTIVE: SURVIVE THE HUNT").withStyle(ChatFormatting.GOLD));
        } else {
            ServerPlayer n = alive.get(random.nextInt(alive.size()));
            mine.target = n.getUUID();
            mine.targetName = n.getName().getString();
            if (init != null) Msg.chat(init, Component.literal("Your target is gone. New OBJECTIVE: KILL " + mine.targetName.toUpperCase()).withStyle(ChatFormatting.GOLD));
        }
    }

    /** Hunt time is over and the initiator is alive. */
    public Outcome onTimeUp(RitualSession s, MinecraftServer server) {
        Trial mine = of(s.initiator);
        if (mine == null || mine.status != Trial.Status.ACTIVE) return Outcome.NONE;
        if (mine.type == TrialType.SURVIVE) return initiatorWins(s, mine, server);
        mine.status = Trial.Status.FAILED;
        failOthers(mine, server, "Time ran out.");
        return Outcome.INITIATOR_LOST;
    }

    private Outcome initiatorWins(RitualSession s, Trial mine, MinecraftServer server) {
        finish(mine, true, server, null);
        failOthers(mine, server, s.initiatorName + " completed the Trial.");
        return Outcome.INITIATOR_WON;
    }

    private void failOthers(Trial except, MinecraftServer server, String reason) {
        for (Trial t : trials) {
            if (t == except || t.status != Trial.Status.ACTIVE) continue;
            finish(t, false, server, reason);
        }
    }

    private void finish(Trial t, boolean success, MinecraftServer server, String reason) {
        t.status = success ? Trial.Status.COMPLETED : Trial.Status.FAILED;
        PlayerData d = RelicsMod.DATA.get(t.owner);
        if (success) d.trialsCompleted++;
        else d.trialsFailed++;
        RelicsMod.DATA.markDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(t.owner);
        if (p == null) return;
        if (success) {
            Msg.title(p, Component.literal("TRIAL COMPLETE").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("Well done."));
            Msg.sound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        } else {
            Msg.title(p, Component.literal("TRIAL FAILED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(reason == null ? "" : reason));
            Msg.sound(p, SoundEvents.ANVIL_LAND, 0.6f, 0.7f);
        }
    }
}
