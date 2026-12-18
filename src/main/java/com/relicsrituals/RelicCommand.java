package com.relicsrituals.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.relicsrituals.RelicsMod;
import com.relicsrituals.ability.AbilityId;
import com.relicsrituals.config.ConfigManager;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.relic.RelicType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.List;

/** /relic ... (player commands + admin commands). Admin commands need operator permission. */
public final class RelicCommand {
    private RelicCommand() {}

    private static final SuggestionProvider<CommandSourceStack> RELICS = (ctx, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(RelicType.values()).map(RelicType::key).toList(), b);
    private static final SuggestionProvider<CommandSourceStack> ABILITIES = (ctx, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(AbilityId.values()).map(a -> a.name().toLowerCase()).toList(), b);
    private static final SuggestionProvider<CommandSourceStack> KINDS = (ctx, b) ->
            SharedSuggestionProvider.suggest(List.of("initial", "recovery"), b);

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> build(dispatcher));
    }

    private static void build(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("relic");

        // ---------- player commands ----------
        root.then(Commands.literal("ping").executes(c -> ok(c, "Relics & Rituals is loaded!")));
        root.then(Commands.literal("help").executes(RelicCommand::help));
        root.then(Commands.literal("info").executes(RelicCommand::info));
        root.then(Commands.literal("cooldowns").executes(RelicCommand::cooldowns));
        root.then(Commands.literal("stats").executes(RelicCommand::stats));
        root.then(Commands.literal("locate")
                .executes(RelicCommand::locateAll)
                .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                        .executes(RelicCommand::locateRelic)));

        // ---------- admin commands ----------
        java.util.function.Predicate<CommandSourceStack> admin =
                source -> source.permissions().hasPermission(
                        new Permission.HasCommandLevel(PermissionLevel.byId(2)));

        // Creative players can give/test a Relic on themselves. Giving to another player stays OP-only.
        root.then(Commands.literal("give")
                .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                        .requires(source -> source.getEntity() instanceof ServerPlayer p && p.getAbilities().instabuild)
                        .executes(c -> giveSelf(c, false)))
                .then(Commands.argument("player", EntityArgument.player()).requires(admin)
                        .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                                .executes(c -> give(c, false)))));
        root.then(Commands.literal("test")
                .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                        .requires(source -> source.getEntity() instanceof ServerPlayer p && p.getAbilities().instabuild)
                        .executes(c -> giveSelf(c, true)))
                .then(Commands.argument("player", EntityArgument.player()).requires(admin)
                        .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                                .executes(c -> give(c, true)))));
        root.then(Commands.literal("remove").requires(admin)
                .then(Commands.argument("player", EntityArgument.player()).executes(RelicCommand::remove)));
        root.then(Commands.literal("list").requires(admin).executes(RelicCommand::list));
        root.then(Commands.literal("reload").requires(admin).executes(c -> {
            RelicsMod.CONFIG.load();
            return ok(c, "Configuration reloaded.");
        }));

        root.then(Commands.literal("cooldown").requires(admin)
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", EntityArgument.player()).executes(RelicCommand::cooldownReset)))
                .then(Commands.literal("set")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("ability", StringArgumentType.word()).suggests(ABILITIES)
                                        .then(Commands.argument("seconds", DoubleArgumentType.doubleArg(0))
                                                .executes(RelicCommand::cooldownSet))))));

        root.then(Commands.literal("ritual").requires(admin)
                .then(Commands.literal("start")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                                        .executes(RelicCommand::ritualStart))))
                .then(Commands.literal("cancel").executes(RelicCommand::ritualCancel))
                .then(Commands.literal("list").executes(RelicCommand::ritualList))
                .then(Commands.literal("setup")
                        .then(Commands.argument("relic", StringArgumentType.word()).suggests(RELICS)
                                .then(Commands.argument("kind", StringArgumentType.word()).suggests(KINDS)
                                        .executes(RelicCommand::ritualSetup)))));

        d.register(root);
    }

    // ============================== helpers ==============================
    private static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static int err(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }

    private static RelicType relicArg(CommandContext<CommandSourceStack> c) {
        return RelicType.parse(StringArgumentType.getString(c, "relic"));
    }

    // ============================== player commands ==============================
    private static int help(CommandContext<CommandSourceStack> c) {
        ok(c, "/relic info - your Relic and abilities");
        ok(c, "/relic cooldowns - your ability cooldowns");
        ok(c, "/relic stats - your statistics");
        ok(c, "/relic locate [relic] - find configured Ritual altars in this dimension");
        ok(c, "/settings - open the settings screen (client mod)");
        ok(c, "Creative: /relic give <relic> or /relic test <relic> (self only).");
        if (Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(c.getSource())) {
            ok(c, "Admin: give, remove, list, test, cooldown reset|set, ritual start|cancel|list|setup, reload");
        }
        return 1;
    }

    private static RelicType currentRelic(ServerPlayer p) {
        RelicType t = RelicsMod.RELICS.activeRelic(p);
        if (t != null) return t;
        return RelicsMod.RELICS.ownedRelic(RelicsMod.DATA.get(p.getUUID()));
    }

    private static int info(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        RelicType t = currentRelic(p);
        if (t == null) {
            return ok(c, d.lostRelic != null
                    ? "You lost your Relic. Complete a Recovery Ritual to get it back."
                    : "You do not own a Relic. Complete a Ritual to obtain one.");
        }
        ok(c, RelicsMod.CONFIG.displayName(t) + " (" + t.theme + ")");
        for (AbilityId a : AbilityId.forRelic(t)) {
            ok(c, (a.slot == 0 ? " Primary: " : " Secondary: ") + a.displayName);
        }
        return 1;
    }

    private static int cooldowns(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        RelicType t = currentRelic(p);
        if (t == null) return ok(c, "You have no Relic.");
        for (AbilityId a : AbilityId.forRelic(t)) {
            long ms = RelicsMod.COOLDOWNS.remainingMs(d, a);
            ok(c, a.displayName + ": " + (ms <= 0 ? "ready" : String.format("%.1f s", ms / 1000.0)));
        }
        return 1;
    }

    private static int stats(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        PlayerData d = RelicsMod.DATA.get(p.getUUID());
        ok(c, "Kills: " + d.kills + "  Deaths: " + d.deaths + "  Abilities used: " + d.abilityUses);
        ok(c, "Rituals completed: " + d.ritualsCompleted + "  failed: " + d.ritualsFailed);
        ok(c, "Trials completed: " + d.trialsCompleted + "  failed: " + d.trialsFailed);
        return 1;
    }

    // ============================== admin commands ==============================
    private static int giveSelf(CommandContext<CommandSourceStack> c, boolean test) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RelicType t = relicArg(c);
        if (t == null) return err(c, "Unknown relic. Use /relic list");
        RelicsMod.RELICS.grant(p, t, test);
        return ok(c, (test ? "Gave you a temporary TEST " : "Gave you the ")
                + RelicsMod.CONFIG.displayName(t) + ". Put it in your offhand to use it.");
    }

    private static int give(CommandContext<CommandSourceStack> c, boolean test) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        RelicType t = relicArg(c);
        if (t == null) return err(c, "Unknown relic. Use /relic list");
        RelicsMod.RELICS.grant(p, t, test);
        return ok(c, (test ? "Gave a temporary TEST " : "Gave the ") + RelicsMod.CONFIG.displayName(t) + " to " + p.getName().getString());
    }

    private static int locateAll(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return locate(c, null);
    }

    private static int locateRelic(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        RelicType t = relicArg(c);
        if (t == null) return err(c, "Unknown relic. Use /relic list");
        return locate(c, t);
    }

    private static int locate(CommandContext<CommandSourceStack> c, RelicType filter) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String dimension = p.level().dimension().identifier().toString();
        int found = 0;
        for (ConfigManager.RitualLocation loc : RelicsMod.CONFIG.rituals.locations) {
            if (!loc.configured || !dimension.equals(loc.dimension)) continue;
            if (filter != null && !filter.name().equalsIgnoreCase(loc.relic)) continue;
            String kind = loc.recovery ? "recovery" : "initial";
            ok(c, loc.relic.toLowerCase() + " " + kind + " altar: X " + loc.x + ", Y " + loc.y + ", Z " + loc.z);
            found++;
        }
        if (found == 0) {
            return err(c, "No configured Ritual altar found in this dimension"
                    + (filter == null ? "." : " for " + filter.key() + ".")
                    + " An OP must place one with /relic ritual setup <relic> <initial|recovery>.");
        }
        return found;
    }

    private static int remove(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        RelicsMod.RELICS.removeAll(p);
        return ok(c, "Removed the Relic(s) of " + p.getName().getString());
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        for (RelicType t : RelicType.values()) {
            StringBuilder sb = new StringBuilder(t.key() + " - " + RelicsMod.CONFIG.displayName(t) + ": ");
            for (AbilityId a : AbilityId.forRelic(t)) sb.append(a.displayName).append(", ");
            ok(c, sb.substring(0, sb.length() - 2));
        }
        return 1;
    }

    private static int cooldownReset(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        RelicsMod.COOLDOWNS.resetAll(RelicsMod.DATA.get(p.getUUID()));
        return ok(c, "Cooldowns reset for " + p.getName().getString());
    }

    private static int cooldownSet(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        AbilityId a = AbilityId.parse(StringArgumentType.getString(c, "ability"));
        if (a == null) return err(c, "Unknown ability.");
        double s = DoubleArgumentType.getDouble(c, "seconds");
        RelicsMod.COOLDOWNS.setRemaining(RelicsMod.DATA.get(p.getUUID()), a, s);
        return ok(c, a.displayName + " cooldown for " + p.getName().getString() + " set to " + s + " s");
    }

    private static int ritualStart(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        RelicType t = relicArg(c);
        if (t == null) return err(c, "Unknown relic.");
        if (!RelicsMod.RITUALS.startTest(p, t)) return err(c, "A Ritual is already active (/relic ritual cancel).");
        return ok(c, "Test Ritual started at the position of " + p.getName().getString());
    }

    private static int ritualCancel(CommandContext<CommandSourceStack> c) {
        boolean cancelled = RelicsMod.RITUALS.cancel(c.getSource().getServer(), "Cancelled by an administrator.");
        return cancelled ? ok(c, "Ritual cancelled (materials refunded).") : err(c, "No active Ritual.");
    }

    private static int ritualList(CommandContext<CommandSourceStack> c) {
        for (ConfigManager.RitualLocation l : RelicsMod.CONFIG.rituals.locations) {
            ok(c, l.id + (l.configured ? "  " + l.dimension + " " + l.x + " " + l.y + " " + l.z : "  (not set up)"));
        }
        return 1;
    }

    /** Builds an altar 3 blocks in front of the admin and saves its position in rituals.json. */
    private static int ritualSetup(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RelicType t = relicArg(c);
        if (t == null) return err(c, "Unknown relic.");
        String kind = StringArgumentType.getString(c, "kind").toLowerCase();
        if (!kind.equals("initial") && !kind.equals("recovery")) return err(c, "Kind must be initial or recovery.");
        ConfigManager.RitualLocation loc = RelicsMod.CONFIG.findLocation(t.name() + (kind.equals("recovery") ? "_RECOVERY" : "_INITIAL"));
        if (loc == null) return err(c, "Location entry missing in rituals.json.");

        ServerLevel lvl = (ServerLevel) p.level();
        BlockPos altar = p.blockPosition().relative(p.getDirection(), 4);
        buildAltar(lvl, altar, t, kind.equals("recovery"));
        loc.configured = true;
        loc.dimension = lvl.dimension().identifier().toString();
        loc.x = altar.getX();
        loc.y = altar.getY();
        loc.z = altar.getZ();
        RelicsMod.CONFIG.saveRituals();
        return ok(c, "Altar " + loc.id + " built at " + altar.getX() + " " + altar.getY() + " " + altar.getZ()
                + ". Right-click the lodestone with the materials in your inventory to start.");
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:" + id));
    }

    private static void buildAltar(ServerLevel lvl, BlockPos c, RelicType t, boolean recovery) {
        Block floor = block(t.altarFloor);
        Block pillar = block(recovery ? "crying_obsidian" : t.altarPillar); // recovery altars look different
        int r = recovery ? 4 : 3;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                lvl.setBlock(c.offset(dx, -1, dz), floor.defaultBlockState(), 3);
                for (int dy = 0; dy <= 4; dy++) lvl.setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        for (int sx : new int[]{-r, r}) {
            for (int sz : new int[]{-r, r}) {
                for (int dy = 0; dy <= 3; dy++) lvl.setBlock(c.offset(sx, dy, sz), pillar.defaultBlockState(), 3);
            }
        }
        lvl.setBlock(c, Blocks.LODESTONE.defaultBlockState(), 3);
    }
}
