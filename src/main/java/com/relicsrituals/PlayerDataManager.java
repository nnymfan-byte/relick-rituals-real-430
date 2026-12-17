package com.relicsrituals.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.relicsrituals.RelicsMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Loads / saves player data and the Relic registry to JSON in the world folder. */
public final class PlayerDataManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class State {
        public Map<String, PlayerData> players = new HashMap<>();
        public Map<String, RelicEntry> relics = new HashMap<>();
    }

    private State state = new State();
    private Path file;
    private boolean dirty;

    public void load(MinecraftServer server) {
        file = server.getWorldPath(LevelResource.ROOT).resolve("relics_state.json");
        state = new State();
        if (Files.exists(file)) {
            try {
                State loaded = GSON.fromJson(Files.readString(file), State.class);
                if (loaded != null) {
                    state = loaded;
                    if (state.players == null) state.players = new HashMap<>();
                    if (state.relics == null) state.relics = new HashMap<>();
                }
            } catch (Exception e) {
                RelicsMod.LOGGER.error("Could not read relics_state.json (a backup copy is kept)", e);
                try {
                    Files.copy(file, file.resolveSibling("relics_state.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {
                }
            }
        }
        dirty = false;
    }

    public PlayerData get(UUID id) {
        return state.players.computeIfAbsent(id.toString(), k -> {
            PlayerData d = new PlayerData();
            d.particles = RelicsMod.CONFIG.settings.defaultParticles;
            d.sounds = RelicsMod.CONFIG.settings.defaultSounds;
            d.cooldownNotifications = RelicsMod.CONFIG.settings.defaultCooldownNotifications;
            return d;
        });
    }

    public Map<String, RelicEntry> relics() {
        return state.relics;
    }

    public Map<String, PlayerData> players() {
        return state.players;
    }

    public void markDirty() {
        dirty = true;
    }

    public void saveIfDirty() {
        if (dirty) saveNow();
    }

    public void saveNow() {
        if (file == null) return;
        try {
            Path tmp = file.resolveSibling("relics_state.json.tmp");
            Files.writeString(tmp, GSON.toJson(state));
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception atomicFail) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (Exception e) {
            RelicsMod.LOGGER.error("Could not save relics_state.json", e);
        }
    }
}
