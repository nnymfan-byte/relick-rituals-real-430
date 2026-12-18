package com.relicsritualspaper;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;
import java.util.UUID;

public final class RelicItems {
    private final NamespacedKey relicKey, ownerKey;
    public RelicItems(RelicsPlugin plugin) {
        relicKey=new NamespacedKey(plugin,"relic_id");
        ownerKey=new NamespacedKey(plugin,"relic_owner");
    }
    public ItemStack create(RelicType type, UUID owner) {
        ItemStack item=new ItemStack(type.material());
        ItemMeta meta=item.getItemMeta();
        if(meta==null) return item;
        meta.setDisplayName(type.color()+"✦ "+type.displayName());
        meta.setLore(List.of("§7An ancient elemental relic.","§8",
            "§ePrimary: §f"+type.primaryAbility(),
            "§eSneak + Right-click: §f"+type.secondaryAbility(),
            "§8","§7Survival and Adventure players may","§7carry only one relic."));
        meta.setCustomModelData(1000+type.ordinal());
        meta.getPersistentDataContainer().set(relicKey,PersistentDataType.STRING,type.id());
        if(owner!=null) meta.getPersistentDataContainer().set(ownerKey,PersistentDataType.STRING,owner.toString());
        item.setItemMeta(meta);
        return item;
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
}