package com.relicsrituals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.relicsrituals.RelicsMod;
import com.relicsrituals.ability.AbilityId;
import com.relicsrituals.ability.AbilityParams;
import com.relicsrituals.relic.RelicType;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the JSON configuration files from config/relics/ :
 * relics.json, abilities.json, cooldowns.json, rituals.json, trials.json, discord.json, settings.json
 * Missing files are created with defaults. Missing keys are added automatically.
 */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ---------- config classes ----------
    public static class RelicCfg { public String displayName; public boolean enabled = true; }
    public static class AbilityCfg { public double range, duration, power, damage; }
    public static class Material { public String item; public int count; public Material() {} public Material(String i, int c) { item = i; count = c; } }
    public static class RitualLocation {
        public String id;
        public String relic;
        public boolean recovery;
        public boolean configured;     // false until an admin runs /relic ritual setup
        public String dimension = "minecraft:overworld";
        public int x, y, z;
        public List<Material> materials = new ArrayList<>();
    }
    public static class RitualsCfg {
        public int prepSeconds = 150;
        public double activationRadius = 40;
        public double protectRadius = 12;
        public boolean uniquePerServer = true;
        public int testRelicMinutes = 30;
        public List<RitualLocation> locations = new ArrayList<>();
    }
    public static class TrialSetting {
        public String type = "KILL_PLAYER";   // KILL_PLAYER, KILL_MULTIPLE, SURVIVE
        public int kills = 2;                 // for KILL_MULTIPLE
        public int huntSeconds = 600;         // length of the Ritual Hunt
    }
    public static class TrialsCfg { public Map<String, TrialSetting> trials = new LinkedHashMap<>(); }
    public static class DiscordCfg { public boolean enabled = false; public String webhookUrl = ""; public String username = "Relics & Rituals"; }
    public static class SettingsCfg {
        public boolean defaultParticles = true;
        public boolean defaultSounds = true;
        public boolean defaultCooldownNotifications = true;
    }

    public static class CooldownsCfg { public Map<String, Double> cooldowns = new LinkedHashMap<>(); }
    public static class AbilitiesCfg { public Map<String, AbilityCfg> abilities = new LinkedHashMap<>(); }
    public static class RelicsCfg { public Map<String, RelicCfg> relics = new LinkedHashMap<>(); }

    public CooldownsCfg cooldowns = new CooldownsCfg();
    public AbilitiesCfg abilities = new AbilitiesCfg();
    public RelicsCfg relics = new RelicsCfg();
    public RitualsCfg rituals = new RitualsCfg();
    public TrialsCfg trials = new TrialsCfg();
    public DiscordCfg discord = new DiscordCfg();
    public SettingsCfg settings = new SettingsCfg();

    private Path dir;

    public void load() {
        dir = FabricLoader.getInstance().getConfigDir().resolve("relics");
        try {
            Files.createDirectories(dir);
        } catch (Exception e) {
            RelicsMod.LOGGER.error("Cannot create config dir", e);
        }

        cooldowns = read("cooldowns.json", CooldownsCfg.class, new CooldownsCfg());
        abilities = read("abilities.json", AbilitiesCfg.class, new AbilitiesCfg());
        relics = read("relics.json", RelicsCfg.class, new RelicsCfg());
        rituals = read("rituals.json", RitualsCfg.class, new RitualsCfg());
        trials = read("trials.json", TrialsCfg.class, new TrialsCfg());
        discord = read("discord.json", DiscordCfg.class, new DiscordCfg());
        settings = read("settings.json", SettingsCfg.class, new SettingsCfg());

        fillDefaults();
        saveAll();
    }

    private void fillDefaults() {
        for (AbilityId id : AbilityId.values()) {
            cooldowns.cooldowns.putIfAbsent(id.name(), id.defaultCooldown);
            abilities.abilities.computeIfAbsent(id.name(), k -> {
                AbilityCfg c = new AbilityCfg();
                c.range = id.defaultRange;
                c.duration = id.defaultDuration;
                c.power = id.defaultPower;
                c.damage = id.defaultDamage;
                return c;
            });
        }
        for (RelicType t : RelicType.values()) {
            relics.relics.computeIfAbsent(t.name(), k -> {
                RelicCfg c = new RelicCfg();
                c.displayName = t.displayName;
                return c;
            });
        }
        // Ritual locations: one initial + one recovery per relic. Admin sets real places with /relic ritual setup.
        RelicType[] all = RelicType.values();
        for (int i = 0; i < all.length; i++) {
            for (boolean recovery : new boolean[]{false, true}) {
                String id = all[i].name() + (recovery ? "_RECOVERY" : "_INITIAL");
                if (findLocation(id) != null) continue;
                RitualLocation loc = new RitualLocation();
                loc.id = id;
                loc.relic = all[i].name();
                loc.recovery = recovery;
                loc.materials.add(new Material("minecraft:diamond", recovery ? 24 : 8));
                if (recovery) loc.materials.add(new Material("minecraft:netherite_ingot", 2));
                loc.materials.add(new Material("minecraft:" + all[i].ritualMaterial, recovery ? 32 : 16));
                rituals.locations.add(loc);
            }
        }
        // Trials: vary types so Rituals are not repetitive. Recovery Rituals are harder.
        String[] initialTypes = {"KILL_PLAYER", "SURVIVE", "KILL_MULTIPLE"};
        String[] recoveryTypes = {"KILL_MULTIPLE", "SURVIVE", "KILL_MULTIPLE"};
        for (int i = 0; i < all.length; i++) {
            final int idx = i;
            trials.trials.computeIfAbsent(all[i].name() + "_INITIAL", k -> {
                TrialSetting s = new TrialSetting();
                s.type = initialTypes[idx % 3];
                s.kills = 2;
                s.huntSeconds = 600;
                return s;
            });
            trials.trials.computeIfAbsent(all[i].name() + "_RECOVERY", k -> {
                TrialSetting s = new TrialSetting();
                s.type = recoveryTypes[idx % 3];
                s.kills = 3;
                s.huntSeconds = 900;
                return s;
            });
        }
    }

    // ---------- accessors ----------
    public double cooldownSeconds(AbilityId id) {
        return cooldowns.cooldowns.getOrDefault(id.name(), id.defaultCooldown);
    }

    public AbilityParams params(AbilityId id) {
        AbilityCfg c = abilities.abilities.get(id.name());
        if (c == null) return new AbilityParams(id.defaultRange, id.defaultDuration, id.defaultPower, id.defaultDamage);
        return new AbilityParams(c.range, c.duration, c.power, c.damage);
    }

    public String displayName(RelicType t) {
        RelicCfg c = relics.relics.get(t.name());
        return c != null && c.displayName != null ? c.displayName : t.displayName;
    }

    public RitualLocation findLocation(String id) {
        for (RitualLocation l : rituals.locations) if (l.id.equalsIgnoreCase(id)) return l;
        return null;
    }

    public TrialSetting trialSetting(RelicType t, boolean recovery) {
        TrialSetting s = trials.trials.get(t.name() + (recovery ? "_RECOVERY" : "_INITIAL"));
        return s != null ? s : new TrialSetting();
    }

    // ---------- io ----------
    private <T> T read(String name, Class<T> cls, T defaults) {
        Path f = dir.resolve(name);
        if (Files.exists(f)) {
            try {
                T v = GSON.fromJson(Files.readString(f), cls);
                if (v != null) return v;
            } catch (Exception e) {
                RelicsMod.LOGGER.error("Invalid {} - using defaults for this run (fix the file or delete it)", name, e);
            }
        }
        return defaults;
    }

    private void write(String name, Object o) {
        try {
            Files.writeString(dir.resolve(name), GSON.toJson(o));
        } catch (Exception e) {
            RelicsMod.LOGGER.error("Cannot write {}", name, e);
        }
    }

    public void saveRituals() {
        write("rituals.json", rituals);
    }

    private void saveAll() {
        write("cooldowns.json", cooldowns);
        write("abilities.json", abilities);
        write("relics.json", relics);
        write("rituals.json", rituals);
        write("trials.json", trials);
        write("discord.json", discord);
        write("settings.json", settings);
    }
}
