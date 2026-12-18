package com.relicsritualspaper;

import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RelicManager {
    private final RelicsPlugin plugin;
    private final RelicItems items;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID,RelicType> owners=new HashMap<>();

    public RelicManager(RelicsPlugin plugin,RelicItems items){
        this.plugin=plugin; this.items=items;
        file=new File(plugin.getDataFolder(),"players.yml");
        data=YamlConfiguration.loadConfiguration(file);
        for(String key:data.getKeys(false)){
            try{RelicType type=RelicType.fromId(data.getString(key,""));if(type!=null)owners.put(UUID.fromString(key),type);}
            catch(IllegalArgumentException ignored){plugin.getLogger().warning("Invalid UUID in players.yml: "+key);}
        }
    }
    public boolean give(Player player,RelicType type){
        if(player.getGameMode()!=GameMode.CREATIVE){
            RelicType current=owned(player);
            if(current!=null){player.sendMessage("§cYou already own "+current.color()+current.displayName()+"§c.");return false;}
        }
        Map<Integer,ItemStack> leftovers=player.getInventory().addItem(items.create(type,player.getUniqueId()));
        leftovers.values().forEach(i->player.getWorld().dropItemNaturally(player.getLocation(),i));
        if(player.getGameMode()!=GameMode.CREATIVE){owners.put(player.getUniqueId(),type);save();}
        player.sendMessage("§aYou received "+type.color()+type.displayName()+"§a!");
        return true;
    }
    public RelicType owned(Player player){
        if(player.getGameMode()==GameMode.CREATIVE)return null;
        RelicType stored=owners.get(player.getUniqueId());
        if(stored!=null)return stored;
        for(ItemStack item:player.getInventory().getContents()){
            RelicType found=items.getType(item);
            if(found!=null){owners.put(player.getUniqueId(),found);save();return found;}
        }
        return null;
    }
    public void reconcile(Player player){
        if(player.getGameMode()==GameMode.CREATIVE)return;
        RelicType keep=owners.get(player.getUniqueId());
        boolean kept=false;
        for(int slot=0;slot<player.getInventory().getSize();slot++){
            ItemStack item=player.getInventory().getItem(slot);
            RelicType type=items.getType(item);
            if(type==null)continue;
            if(keep==null)keep=type;
            if(type!=keep||kept){
                player.getInventory().setItem(slot,null);
                player.sendMessage("§cAn extra relic was blocked. Ask an administrator about recovery.");
            }else kept=true;
        }
        if(keep!=null){owners.put(player.getUniqueId(),keep);save();}
    }
    public void save(){
        for(Map.Entry<UUID,RelicType> entry:owners.entrySet())data.set(entry.getKey().toString(),entry.getValue().id());
        try{data.save(file);}catch(IOException e){plugin.getLogger().severe("Could not save players.yml: "+e.getMessage());}
    }
}