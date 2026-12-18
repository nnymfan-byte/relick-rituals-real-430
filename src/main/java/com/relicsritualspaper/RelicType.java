package com.relicsritualspaper;

import org.bukkit.ChatColor;
import org.bukkit.Material;

public enum RelicType {
    INFERNO_CORE("inferno_core", "Inferno Core", Material.MAGMA_CREAM, ChatColor.RED, "Flame Burst", "Infernal Dash"),
    TIDAL_HEART("tidal_heart", "Tidal Heart", Material.HEART_OF_THE_SEA, ChatColor.AQUA, "Tidal Wave", "Ocean's Protection"),
    STORM_SIGIL("storm_sigil", "Storm Sigil", Material.LIGHTNING_ROD, ChatColor.LIGHT_PURPLE, "Thunderstrike", "Lightning Dash"),
    EARTHEN_HEART("earthen_heart", "Earthen Heart", Material.ECHO_SHARD, ChatColor.GREEN, "Earthquake", "Stone Guard"),
    FROST_CROWN("frost_crown", "Frost Crown", Material.PACKED_ICE, ChatColor.BLUE, "Frost Nova", "Frozen Prison"),
    SHADOW_ESSENCE("shadow_essence", "Shadow Essence", Material.ENDER_EYE, ChatColor.DARK_PURPLE, "Shadow Step", "Void Pulse"),
    CELESTIAL_LIGHT("celestial_light", "Celestial Light", Material.NETHER_STAR, ChatColor.GOLD, "Radiant Burst", "Divine Protection"),
    NATURES_SOUL("natures_soul", "Nature's Soul", Material.EMERALD, ChatColor.DARK_GREEN, "Nature's Wrath", "Natural Regeneration");

    private final String id, name, primary, secondary;
    private final Material material;
    private final ChatColor color;
    RelicType(String id, String name, Material material, ChatColor color, String primary, String secondary) {
        this.id=id; this.name=name; this.material=material; this.color=color; this.primary=primary; this.secondary=secondary;
    }
    public String id(){return id;} public String displayName(){return name;}
    public Material material(){return material;} public ChatColor color(){return color;}
    public String primaryAbility(){return primary;} public String secondaryAbility(){return secondary;}
    public static RelicType fromId(String id) {
        for (RelicType type:values()) if(type.id.equalsIgnoreCase(id)) return type;
        return null;
    }
}