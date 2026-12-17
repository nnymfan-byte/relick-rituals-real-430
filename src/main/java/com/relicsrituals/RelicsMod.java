package com.relicsrituals;

import com.relicsrituals.ability.AbilityManager;
import com.relicsrituals.ability.CooldownManager;
import com.relicsrituals.ability.EffectsManager;
import com.relicsrituals.command.RelicCommand;
import com.relicsrituals.config.ConfigManager;
import com.relicsrituals.data.PlayerData;
import com.relicsrituals.data.PlayerDataManager;
import com.relicsrituals.discord.DiscordManager;
import com.relicsrituals.network.Payloads;
import com.relicsrituals.relic.RelicItems;
import com.relicsrituals.relic.RelicManager;
import com.relicsrituals.ritual.RitualManager;
import com.relicsrituals.trial.TrialManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint. Creates the managers and wires the Fabric events.
 * Server is authoritative: abilities, cooldowns, Relics and Rituals are all decided here.
 */
public class RelicsMod implements ModInitializer {
    public static final String MOD_ID = "relics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ConfigManager CONFIG;
    public static PlayerDataManager DATA;
    public static RelicManager RELICS;
    public static CooldownManager COOLDOWNS;
    public static EffectsManager EFFECTS;
    public static AbilityManager ABILITIES;
    public static TrialManager TRIALS;
    public static RitualManager RITUALS;
    public static DiscordManager DISCORD;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        CONFIG = new ConfigManager();
        CONFIG.load();
        DATA = new PlayerDataManager();
        RELICS = new RelicManager();
        COOLDOWNS = new CooldownManager();
        EFFECTS = new EffectsManager();
        ABILITIES = new AbilityManager();
        TRIALS = new TrialManager();
        RITUALS = new RitualManager();
        DISCORD = new DiscordManager();

        RelicItems.register();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            for (com.relicsrituals.relic.RelicType t : com.relicsrituals.relic.RelicType.values()) {
                entries.accept(RelicItems.item(t));
            }
        });
        Payloads.register();
        RelicCommand.register();
        registerEvents();
        LOGGER.info("Relics & Rituals loaded.");
    }

    private void registerEvents() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> DATA.load(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            RITUALS.shutdown(server);
            EFFECTS.shutdown(server);
            DATA.saveNow();
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int t = server.getTickCount();
            EFFECTS.tick(server);
            if (t % 5 == 0) COOLDOWNS.tick(server);
            if (t % 20 == 0) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) RELICS.scan(p);
                RELICS.purgeExpired();
                RITUALS.tick(server);
            }
            if (t % 100 == 0) DATA.saveIfDirty();
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            Payloads.syncSettings(p);
            RITUALS.deliverPending(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer p = handler.getPlayer();
            RITUALS.onDisconnect(p);
            EFFECTS.clearPlayer(p.getUUID());
            DATA.saveIfDirty();
        });

        // Death: the Relic disappears BEFORE drops are created.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p) {
                RELICS.onDeath(p);
                EFFECTS.clearPlayer(p.getUUID());
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer victim) {
                ServerPlayer killer = source.getEntity() instanceof ServerPlayer k && k != victim ? k : null;
                DATA.get(victim.getUUID()).deaths++;
                if (killer != null) DATA.get(killer.getUUID()).kills++;
                DATA.markDirty();
                RITUALS.onPlayerDeath(victim, killer);
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> EFFECTS.allowDamage(entity, source));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (!blocked) EFFECTS.afterDamage(entity, source, taken);
        });

        // Dropped Relics go back to the owner; stale clone armor stands (after a crash) are removed.
        ServerEntityEvents.ENTITY_LOAD.register((Entity entity, ServerLevel world) -> {
            if (entity instanceof ItemEntity ie && RelicItems.isRelic(ie.getItem())) {
                world.getServer().execute(() -> RELICS.handleDroppedItem(ie));
            } else if (entity instanceof ArmorStand as && as.getTags().contains("relics_clone") && !EFFECTS.isClone(as.getUUID())) {
                world.getServer().execute(as::discard);
            }
        });

        // Relics cannot be placed into item frames, armor stands, etc.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                RelicItems.isRelic(player.getItemInHand(hand)) ? InteractionResult.FAIL : InteractionResult.PASS);

        // Right-click on a Ritual altar.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            return RITUALS.tryActivate(sp, hit.getBlockPos(), (ServerLevel) world) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }
}
