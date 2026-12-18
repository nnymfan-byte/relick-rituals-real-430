package com.relicsrituals.paper;

import org.bukkit.Material;

public enum RelicType {
    VOID("Void Relic", Material.ENDER_EYE, Material.ENDER_PEARL), STORM("Storm Relic", Material.LIGHTNING_ROD, Material.LIGHTNING_ROD), BLOOD("Blood Relic", Material.REDSTONE, Material.REDSTONE_BLOCK), GRAVITY("Gravity Relic", Material.AMETHYST_SHARD, Material.AMETHYST_SHARD), PHANTOM("Phantom Relic", Material.PHANTOM_MEMBRANE, Material.PHANTOM_MEMBRANE), FROST("Frost Relic", Material.BLUE_ICE, Material.BLUE_ICE), EMBER("Ember Relic", Material.BLAZE_POWDER, Material.BLAZE_ROD), ECHO("Echo Relic", Material.ECHO_SHARD, Material.ECHO_SHARD), AEGIS("Aegis Relic", Material.NETHERITE_SCRAP, Material.IRON_BLOCK), NATURE("Nature Relic", Material.VINE, Material.MOSS_BLOCK), TIME("Time Relic", Material.CLOCK, Material.CLOCK);
    public final String display; public final Material icon; public final Material ritualMaterial;
    RelicType(String display, Material icon, Material ritualMaterial) { this.display=display; this.icon=icon; this.ritualMaterial=ritualMaterial; }
    public String key() { return name().toLowerCase(); }
    public static RelicType parse(String input) { if(input==null)return null; String n=input.toLowerCase().replace("relic","").replace("_","").replace(" ",""); for(RelicType t:values())if(t.key().replace("_","").equals(n))return t; return null; }
}
