package com.relicsrituals.relic;

import net.minecraft.ChatFormatting;

/** The 11 Relics of Season 1. Visual model uses a vanilla item model (no resource pack needed). */
public enum RelicType {
    VOID("Void Relic", ChatFormatting.DARK_PURPLE, "Mobility", "ender_eye", "ender_pearl", "polished_blackstone_bricks", "purpur_pillar"),
    STORM("Storm Relic", ChatFormatting.YELLOW, "Lightning", "lightning_rod", "lightning_rod", "copper_block", "cut_copper"),
    BLOOD("Blood Relic", ChatFormatting.DARK_RED, "Combat", "redstone", "redstone_block", "nether_bricks", "red_nether_bricks"),
    GRAVITY("Gravity Relic", ChatFormatting.LIGHT_PURPLE, "Gravity Manipulation", "amethyst_shard", "amethyst_shard", "amethyst_block", "purpur_block"),
    PHANTOM("Phantom Relic", ChatFormatting.DARK_AQUA, "Illusions", "phantom_membrane", "phantom_membrane", "deepslate_tiles", "crying_obsidian"),
    FROST("Frost Relic", ChatFormatting.AQUA, "Ice", "blue_ice", "blue_ice", "packed_ice", "blue_ice"),
    EMBER("Ember Relic", ChatFormatting.GOLD, "Fire", "blaze_powder", "blaze_rod", "magma_block", "blackstone"),
    ECHO("Echo Relic", ChatFormatting.DARK_GREEN, "Sound", "echo_shard", "echo_shard", "deepslate_bricks", "sculk"),
    AEGIS("Aegis Relic", ChatFormatting.WHITE, "Defense", "netherite_scrap", "iron_block", "iron_block", "gold_block"),
    NATURE("Nature Relic", ChatFormatting.GREEN, "Nature", "vine", "moss_block", "moss_block", "mossy_stone_bricks"),
    TIME("Time Relic", ChatFormatting.BLUE, "Time Manipulation", "clock", "clock", "smooth_quartz", "quartz_pillar");

    public final String displayName;
    public final ChatFormatting color;
    public final String theme;
    public final String vanillaModel;
    public final String ritualMaterial;
    public final String altarFloor;
    public final String altarPillar;

    RelicType(String displayName, ChatFormatting color, String theme, String vanillaModel,
              String ritualMaterial, String altarFloor, String altarPillar) {
        this.displayName = displayName;
        this.color = color;
        this.theme = theme;
        this.vanillaModel = vanillaModel;
        this.ritualMaterial = ritualMaterial;
        this.altarFloor = altarFloor;
        this.altarPillar = altarPillar;
    }

    public String key() {
        return name().toLowerCase();
    }

    /** Accepts "void", "VOID", "Void Relic", "voidrelic" ... */
    public static RelicType parse(String s) {
        if (s == null) return null;
        String n = s.toLowerCase().replace("relic", "").replace("_", "").replace(" ", "").trim();
        for (RelicType t : values()) {
            if (t.key().equals(n)) return t;
        }
        return null;
    }
}
