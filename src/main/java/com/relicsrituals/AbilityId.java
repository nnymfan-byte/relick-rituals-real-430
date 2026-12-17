package com.relicsrituals.ability;

import com.relicsrituals.relic.RelicType;

import java.util.ArrayList;
import java.util.List;

/** All 22 abilities with their default (configurable) values. */
public enum AbilityId {
    VOID_DASH(RelicType.VOID, 0, "Void Dash", 8, 0, 0, 1.8, 0),
    VOID_STEP(RelicType.VOID, 1, "Void Step", 15, 8, 0, 0, 0),
    THUNDER_STRIKE(RelicType.STORM, 0, "Thunder Strike", 18, 40, 0, 0, 0),
    STORM_SURGE(RelicType.STORM, 1, "Storm Surge", 16, 6, 0, 1.6, 2),
    BLOOD_MARK(RelicType.BLOOD, 0, "Blood Mark", 20, 25, 10, 0.25, 0),
    BLOOD_RUSH(RelicType.BLOOD, 1, "Blood Rush", 30, 0, 6, 1, 0),
    GRAVITY_PULL(RelicType.GRAVITY, 0, "Gravity Pull", 16, 10, 0, 1.2, 0),
    GRAVITY_BURST(RelicType.GRAVITY, 1, "Gravity Burst", 16, 8, 0, 1.6, 0),
    PHANTOM_CLONE(RelicType.PHANTOM, 0, "Phantom Clone", 25, 0, 10, 0, 0),
    VANISH(RelicType.PHANTOM, 1, "Vanish", 30, 0, 6, 0, 0),
    FROST_TRAP(RelicType.FROST, 0, "Frost Trap", 20, 4, 6, 2, 0),
    ICE_WALL(RelicType.FROST, 1, "Ice Wall", 20, 0, 8, 0, 0),
    FLAME_BURST(RelicType.EMBER, 0, "Flame Burst", 14, 5, 4, 0.6, 4),
    FIRE_TRAIL(RelicType.EMBER, 1, "Fire Trail", 22, 1.5, 8, 0, 1.5),
    SONIC_PULSE(RelicType.ECHO, 0, "Sonic Pulse", 14, 12, 0, 1.8, 3),
    ECHO_SCAN(RelicType.ECHO, 1, "Echo Scan", 25, 40, 6, 0, 0),
    ENERGY_SHIELD(RelicType.AEGIS, 0, "Energy Shield", 25, 0, 6, 3, 0),
    COUNTER(RelicType.AEGIS, 1, "Counter", 15, 0, 2, 1.8, 0),
    ROOT_TRAP(RelicType.NATURE, 0, "Root Trap", 20, 20, 3, 0, 0),
    VINE_WHIP(RelicType.NATURE, 1, "Vine Whip", 14, 20, 0, 1.5, 0),
    TIME_STOP(RelicType.TIME, 0, "Time Stop", 60, 20, 2, 0, 0),
    TIME_DASH(RelicType.TIME, 1, "Time Dash", 10, 0, 0, 2.2, 0);

    public final RelicType relic;
    public final int slot;
    public final String displayName;
    public final double defaultCooldown;
    public final double defaultRange;
    public final double defaultDuration;
    public final double defaultPower;
    public final double defaultDamage;

    AbilityId(RelicType relic, int slot, String displayName, double cooldown,
              double range, double duration, double power, double damage) {
        this.relic = relic;
        this.slot = slot;
        this.displayName = displayName;
        this.defaultCooldown = cooldown;
        this.defaultRange = range;
        this.defaultDuration = duration;
        this.defaultPower = power;
        this.defaultDamage = damage;
    }

    public static AbilityId of(RelicType relic, int slot) {
        for (AbilityId id : values()) {
            if (id.relic == relic && id.slot == slot) return id;
        }
        return null;
    }

    public static List<AbilityId> forRelic(RelicType relic) {
        List<AbilityId> list = new ArrayList<>();
        for (AbilityId id : values()) if (id.relic == relic) list.add(id);
        return list;
    }

    /** Accepts "TimeStop", "time_stop", "Time Stop"... */
    public static AbilityId parse(String s) {
        if (s == null) return null;
        String n = s.toLowerCase().replace("_", "").replace(" ", "");
        for (AbilityId id : values()) {
            if (id.name().toLowerCase().replace("_", "").equals(n)) return id;
        }
        return null;
    }
}
