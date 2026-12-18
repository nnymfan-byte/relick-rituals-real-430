package com.relicsritualspaper;

import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.io.IOException;
import java.util.*;

public final class RelicManager {
    private final RelicsPlugin plugin;
    private final RelicItems items;
    private final RelicDatabase database;
    private final Map<UUID,RelicType> owners=new HashMap<>();

    public RelicManager(RelicsPlugin plugin,RelicItems items,RelicDatabase database){
        this.plugin=plugin;this.items=items;this.database=database;
        // One-time migration from the earlier YAML ownership file.
        File legacy=new File(plugin.getDataFolder(),"players.yml");
        if(legacy.exists()){
            YamlConfiguration old=YamlConfiguration.loadConfiguration(legacy);
            for(String key:old.getKeys(false)){
                try{
                    UUID uuid=UUID.fromString(key);
                    RelicType type=RelicType.fromId(old.getString(key,""));
                    if(type!=null&&database.getRelic(uuid)==null)database.setRelic(uuid,type.id());
                }catch(IllegalArgumentException ignored){plugin.getLogger().warning("Invalid UUID in legacy players.yml: "+key);}
            }
            File migrated=new File(plugin.getDataFolder(),"players.yml.migrated");
            if(!legacy.renameTo(migrated))plugin.getLogger().warning("Could not rename legacy players.yml after SQLite migration.");
        }
    }

    public boolean give(Player player,RelicType type){
        if(player.getGameMode()!=GameMode.CREATIVE){
            RelicType current=owned(player);
            if(current!=null){player.sendMessage("§cYou already own "+current.color()+current.displayName()+"§c.");return false;}
        }
        ItemStack relic=items.create(type,player.getUniqueId(),player.getGameMode()==GameMode.CREATIVE);
        Map<Integer,ItemStack> leftovers=player.getInventory().addItem(relic);
        if(!leftovers.isEmpty()){
            player.sendMessage("§cYour inventory is full. Make space before claiming this relic.");
            return false;
        }
        if(player.getGameMode()!=GameMode.CREATIVE){
            owners.put(player.getUniqueId(),type);
            database.setRelic(player.getUniqueId(),type.id());
        }
        player.sendMessage("§aYou received "+type.color()+type.displayName()+"§a!");
        return true;
    }

    public RelicType owned(Player player){
        if(player.getGameMode()==GameMode.CREATIVE)return null;
        UUID uuid=player.getUniqueId();
        RelicType cached=owners.get(uuid);
        if(cached!=null)return cached;
        RelicType stored=RelicType.fromId(database.getRelic(uuid));
        if(stored!=null){owners.put(uuid,stored);return stored;}
        for(ItemStack item:player.getInventory().getContents()){
            if(items.isCreativeTest(item))continue;
            RelicType found=items.getType(item);
            if(found!=null){
                UUID itemOwner=items.getOwner(item);
                if(itemOwner==null||itemOwner.equals(uuid)){
                    owners.put(uuid,found);database.setRelic(uuid,found.id());return found;
                }
            }
        }
        for(ItemStack item:player.getEnderChest().getContents()){
            RelicType found=items.getType(item);
            UUID itemOwner=items.getOwner(item);
            if(found!=null&&(itemOwner==null||itemOwner.equals(uuid))){
                owners.put(uuid,found);database.setRelic(uuid,found.id());return found;
            }
        }
        return null;
    }

    public void reconcile(Player player){
        if(player.getGameMode()==GameMode.CREATIVE)return;
        for(int slot=0;slot<player.getInventory().getSize();slot++){
            ItemStack item=player.getInventory().getItem(slot);
            if(items.isCreativeTest(item))player.getInventory().setItem(slot,null);
        }
        for(int slot=0;slot<player.getEnderChest().getSize();slot++){
            ItemStack item=player.getEnderChest().getItem(slot);
            if(items.isCreativeTest(item))player.getEnderChest().setItem(slot,null);
        }
        UUID uuid=player.getUniqueId();
        RelicType keep=owned(player);
        boolean kept=false;
        for(int slot=0;slot<player.getInventory().getSize();slot++){
            ItemStack item=player.getInventory().getItem(slot);
            RelicType type=items.getType(item);
            if(type==null)continue;
            UUID boundOwner=items.getOwner(item);
            boolean belongs=boundOwner==null||boundOwner.equals(uuid);
            if(keep==null&&belongs){keep=type;owners.put(uuid,type);database.setRelic(uuid,type.id());}
            if(!belongs||type!=keep||kept){
                // Never silently destroy a second relic. Preserve it in the player's
                // inventory by moving it to a protected recovery mailbox item stack.
                plugin.getLogger().warning("Extra or foreign relic detected for "+player.getName()+"; quarantining it.");
                player.getInventory().setItem(slot,null);
                UUID recoveryOwner=boundOwner!=null?boundOwner:uuid;
                RecoveryMailbox.store(plugin,recoveryOwner,item);
                player.sendMessage(boundOwner!=null&&!boundOwner.equals(uuid)
                    ?"§cA relic bound to another player was returned to its owner's recovery mailbox."
                    :"§cAn extra relic was secured in your recovery mailbox. Contact an admin to restore it after your current relic is removed.");
            }else {
                kept=true;
                if(item.getAmount()>1) {
                    ItemStack extras=item.clone();
                    extras.setAmount(item.getAmount()-1);
                    item.setAmount(1);
                    RecoveryMailbox.store(plugin,uuid,extras);
                    player.sendMessage("§cExtra copies inside a relic stack were secured in your recovery mailbox.");
                }
            }
        }
        for(int slot=0;slot<player.getEnderChest().getSize();slot++){
            ItemStack item=player.getEnderChest().getItem(slot);
            if(!items.isRelic(item))continue;
            player.getEnderChest().setItem(slot,null);
            UUID boundOwner=items.getOwner(item);
            UUID recoveryOwner=boundOwner!=null?boundOwner:uuid;
            RecoveryMailbox.store(plugin,recoveryOwner,item);
            player.sendMessage(boundOwner!=null&&!boundOwner.equals(uuid)
                ?"§cA foreign relic from your Ender Chest was returned to its owner's recovery mailbox."
                :"§cA relic found in your Ender Chest was secured in your recovery mailbox.");
        }
    }

    public boolean recover(Player player){
        RelicType registered=owned(player);
        if(registered!=null){
            for(ItemStack carried:player.getInventory().getContents())if(items.isRelic(carried))return false;
            for(ItemStack stored:player.getEnderChest().getContents())if(items.isRelic(stored))return false;
        }
        boolean restored=RecoveryMailbox.claim(plugin,player,registered,items);
        if(restored)owned(player);
        return restored;
    }

    public boolean remove(Player player){
        UUID uuid=player.getUniqueId();
        owners.remove(uuid);database.removeRelic(uuid);
        for(int slot=0;slot<player.getInventory().getSize();slot++){
            ItemStack item=player.getInventory().getItem(slot);
            if(!items.isRelic(item))continue;
            UUID bound=items.getOwner(item);
            if(bound!=null&&!bound.equals(uuid))RecoveryMailbox.store(plugin,bound,item);
            player.getInventory().setItem(slot,null);
        }
        for(int slot=0;slot<player.getEnderChest().getSize();slot++){
            ItemStack item=player.getEnderChest().getItem(slot);
            if(!items.isRelic(item))continue;
            UUID bound=items.getOwner(item);
            if(bound!=null&&!bound.equals(uuid))RecoveryMailbox.store(plugin,bound,item);
            player.getEnderChest().setItem(slot,null);
        }
        player.sendMessage("§eYour registered relic has been removed.");
        return true;
    }
    public void save(){ /* SQLite writes are committed per statement. */ }
}
