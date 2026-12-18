package com.relicsritualspaper;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

public final class RecoveryMailbox {
    private RecoveryMailbox(){}
    public static synchronized void store(RelicsPlugin plugin,UUID owner,ItemStack item){
        File file=new File(plugin.getDataFolder(),"recovery.yml");
        YamlConfiguration data=YamlConfiguration.loadConfiguration(file);
        List<String> entries=new ArrayList<>(data.getStringList(owner.toString()));
        for(int i=0;i<item.getAmount();i++) {
            ItemStack single=item.clone();
            single.setAmount(1);
            entries.add(Base64.getEncoder().encodeToString(single.serializeAsBytes()));
        }
        data.set(owner.toString(),entries);
        save(plugin,file,data);
    }
    public static synchronized boolean claim(RelicsPlugin plugin,Player player,RelicType registered,RelicItems items){
        File file=new File(plugin.getDataFolder(),"recovery.yml");
        YamlConfiguration data=YamlConfiguration.loadConfiguration(file);
        List<String> entries=new ArrayList<>(data.getStringList(player.getUniqueId().toString()));
        if(entries.isEmpty())return false;
        try{
            ItemStack item=ItemStack.deserializeBytes(Base64.getDecoder().decode(entries.get(0)));
            if(item==null||player.getInventory().firstEmpty()<0)return false;
            RelicType recovered=items.getType(item);
            java.util.UUID bound=items.getOwner(item);
            if(recovered==null||(registered!=null&&registered!=recovered)||(bound!=null&&!bound.equals(player.getUniqueId())))return false;
            player.getInventory().addItem(item);
            entries.remove(0);
            data.set(player.getUniqueId().toString(),entries.isEmpty()?null:entries);
            save(plugin,file,data);
            player.sendMessage("§aRecovered one secured relic. Mailbox items left: "+entries.size());
            return true;
        }catch(IllegalArgumentException ex){
            plugin.getLogger().warning("Invalid recovery entry for "+player.getUniqueId());
            entries.remove(0);data.set(player.getUniqueId().toString(),entries);save(plugin,file,data);return false;
        }
    }
    public static int count(RelicsPlugin plugin,UUID owner){
        File file=new File(plugin.getDataFolder(),"recovery.yml");
        return YamlConfiguration.loadConfiguration(file).getStringList(owner.toString()).size();
    }
    private static void save(RelicsPlugin plugin,File file,YamlConfiguration data){
        try{data.save(file);}catch(IOException ex){plugin.getLogger().severe("Could not save recovery mailbox: "+ex.getMessage());}
    }
}
