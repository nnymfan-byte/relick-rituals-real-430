package com.relicsritualspaper;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RelicsCommand implements CommandExecutor,TabCompleter {
    private final RelicsPlugin plugin;private final RelicManager relics;
    public RelicsCommand(RelicsPlugin plugin,RelicManager relics){this.plugin=plugin;this.relics=relics;}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(args.length==0||args[0].equalsIgnoreCase("help")){sender.sendMessage("§6Relics & Rituals §7commands: /relics list, info, give, remove, recover, reload");return true;}
        switch(args[0].toLowerCase(Locale.ROOT)){
            case "list"->{sender.sendMessage("§6Available relics:");for(RelicType t:RelicType.values())sender.sendMessage(t.color()+"• "+t.displayName()+" §7— "+t.primaryAbility()+" / "+t.secondaryAbility());return true;}
            case "info"->{if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}RelicType t=relics.owned(p);sender.sendMessage(t==null?"§7You do not own a relic.":"§6Your relic: "+t.color()+t.displayName()+" §7| "+t.primaryAbility()+" / "+t.secondaryAbility());return true;}
            case "give"->{if(!sender.hasPermission("relics.admin")){sender.sendMessage("§cNo permission.");return true;}if(args.length<3){sender.sendMessage("§cUsage: /relics give <player> <relic_id>");return true;}Player p=Bukkit.getPlayerExact(args[1]);RelicType t=RelicType.fromId(args[2]);if(p==null||t==null){sender.sendMessage("§cPlayer or relic not found. Use /relics list.");return true;}relics.give(p,t);return true;}
            case "remove"->{if(!sender.hasPermission("relics.admin")){sender.sendMessage("§cNo permission.");return true;}if(args.length<2){sender.sendMessage("§cUsage: /relics remove <player>");return true;}Player p=Bukkit.getPlayerExact(args[1]);if(p==null){sender.sendMessage("§cPlayer must be online.");return true;}relics.remove(p);sender.sendMessage("§aRemoved registered relic from "+p.getName()+".");return true;}
            case "recover"->{if(!(sender instanceof Player p)){sender.sendMessage("Players only.");return true;}if(relics.owned(p)!=null){sender.sendMessage("§cRemove your current relic before recovering another.");return true;}int count=RecoveryMailbox.count(plugin,p.getUniqueId());if(count==0){sender.sendMessage("§7Your recovery mailbox is empty.");return true;}RecoveryMailbox.claim(plugin,p);return true;}
            case "reload"->{if(!sender.hasPermission("relics.admin")){sender.sendMessage("§cNo permission.");return true;}plugin.reloadConfig();sender.sendMessage("§aConfiguration reloaded.");return true;}
            default->{sender.sendMessage("§cUnknown command. Use /relics help.");return true;}
        }
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){
        if(args.length==1)return List.of("help","list","info","give","remove","recover","reload");
        if(args.length==2&&args[0].equalsIgnoreCase("give"))return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        if(args.length==3&&args[0].equalsIgnoreCase("give")){List<String> ids=new ArrayList<>();for(RelicType t:RelicType.values())ids.add(t.id());return ids;}
        return List.of();
    }
}