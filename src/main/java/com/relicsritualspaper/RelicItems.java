package com.relicsritualspaper;

import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;
import java.util.UUID;

public final class RelicItems {
    private final NamespacedKey relicKey, ownerKey, creativeTestKey;
    public RelicItems(RelicsPlugin plugin) {
        relicKey=new NamespacedKey(plugin,"relic_id");
        ownerKey=new NamespacedKey(plugin,"relic_owner");
        creativeTestKey=new NamespacedKey(plugin,"creative_test_relic");
    }
    public ItemStack create(RelicType type, UUID owner) { return create(type, owner, false); }
    public ItemStack create(RelicType type, UUID owner, boolean creativeTest) {
        ItemStack item=new ItemStack(type.material());
        ItemMeta meta=item.getItemMeta();
        if(meta==null) return item;
        meta.setDisplayName(type.color()+"✦ "+type.displayName());
        meta.setMaxStackSize(1);
        meta.setLore(List.of("§8Ancient elemental artifact","§7"+description(type),"§8",
            "§6◆ Primary: §f"+type.primaryAbility(),
            "§b◆ Sneak + Right-click: §f"+type.secondaryAbility(),
            "§8","§7One relic per Survival/Adventure player."));
        meta.addEnchant(Enchantment.UNBREAKING,1,true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.setCustomModelData(1000+type.ordinal());
        meta.getPersistentDataContainer().set(relicKey,PersistentDataType.STRING,type.id());
        if(owner!=null) meta.getPersistentDataContainer().set(ownerKey,PersistentDataType.STRING,owner.toString());
        if(creativeTest) meta.getPersistentDataContainer().set(creativeTestKey,PersistentDataType.BYTE,(byte)1);
        item.setItemMeta(meta);
        return item;
    }

    private String description(RelicType type) {
        return switch(type) {
            case INFERNO_CORE -> "A heart of living flame, warm to the touch.";
            case TIDAL_HEART -> "A deep-sea treasure carrying an endless tide.";
            case STORM_SIGIL -> "A charged sigil that hums before a storm.";
            case EARTHEN_HEART -> "An ancient stone core rooted in the world.";
            case FROST_CROWN -> "A frozen crown that never melts.";
            case SHADOW_ESSENCE -> "A fragment of the void between worlds.";
            case CELESTIAL_LIGHT -> "A radiant star sealed in a relic.";
            case NATURES_SOUL -> "A seed of life from the oldest forest.";
        };
    }

    public RelicType getType(ItemStack item) {
        if(item==null||!item.hasItemMeta()) return null;
        String id=item.getItemMeta().getPersistentDataContainer().get(relicKey,PersistentDataType.STRING);
        return id==null?null:RelicType.fromId(id);
    }
    public UUID getOwner(ItemStack item) {
        if(item==null||!item.hasItemMeta()) return null;
        String value=item.getItemMeta().getPersistentDataContainer().get(ownerKey,PersistentDataType.STRING);
        if(value==null) return null;
        try{return UUID.fromString(value);}catch(IllegalArgumentException ignored){return null;}
    }
    public boolean isRelic(ItemStack item){return getType(item)!=null;}
    public boolean isCreativeTest(ItemStack item){return item!=null&&item.hasItemMeta()&&item.getItemMeta().getPersistentDataContainer().has(creativeTestKey,PersistentDataType.BYTE);}
}