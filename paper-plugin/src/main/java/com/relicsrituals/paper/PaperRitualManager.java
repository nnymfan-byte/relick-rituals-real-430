package com.relicsrituals.paper;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/** Paper implementation of the original preparation + opposing Trials + Hunt ritual flow. */
public final class PaperRitualManager {
    private final RelicsRitualsPlugin plugin;
    private Session active;

    private static final class Session {
        UUID initiator;
        String initiatorName, altarId;
        RelicType relic;
        Location altar;
        boolean recovery;
        long prepEnd, huntEnd;
        Phase phase = Phase.PREPARATION;
        final Set<UUID> hunters = new LinkedHashSet<>();
        UUID target;
        String targetName;
        String objective = "KILL_PLAYER";
        int required = 1, progress;
        final Map<UUID, String> objectives = new HashMap<>();
    }
    private enum Phase { PREPARATION, HUNT }

    public PaperRitualManager(RelicsRitualsPlugin plugin) { this.plugin = plugin; }

    public void buildAltar(Location center) {
        World w = center.getWorld();
        if (w == null) return;
        int x=center.getBlockX(), y=center.getBlockY(), z=center.getBlockZ();
        center.getBlock().setType(Material.LODESTONE);
        for (int dx=-2; dx<=2; dx++) for (int dz=-2; dz<=2; dz++) {
            Block b=w.getBlockAt(x+dx,y-1,z+dz);
            b.setType(Math.abs(dx)==2 || Math.abs(dz)==2 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.POLISHED_DEEPSLATE);
        }
        for (int[] c : new int[][]{{-2,-2},{-2,2},{2,-2},{2,2}}) {
            for(int dy=0;dy<3;dy++) w.getBlockAt(x+c[0],y+dy,z+c[1]).setType(dy==2?Material.CRYING_OBSIDIAN:Material.POLISHED_BLACKSTONE_BRICKS);
            w.getBlockAt(x+c[0],y+3,z+c[1]).setType(Material.SOUL_LANTERN);
        }
        for (int[] c : new int[][]{{0,-2},{0,2},{-2,0},{2,0}}) w.getBlockAt(x+c[0],y,z+c[1]).setType(Material.AMETHYST_BLOCK);
        w.getBlockAt(x,y+1,z).setType(Material.AIR);
        w.getBlockAt(x,y+2,z).setType(Material.AIR);
    }

    public boolean activate(Player p, String altarId, Location altar) {
        if (active != null) { fail(p,"Un autre Ritual est déjà en cours."); return true; }
        String[] parts=altarId.split("_");
        if(parts.length<2) return true;
        RelicType relic=RelicType.parse(parts[0]);
        boolean recovery=altarId.endsWith("_RECOVERY");
        if(relic==null) return true;

        String base="players."+p.getUniqueId();
        String owned=plugin.getConfig().getString(base+".owned","");
        String lost=plugin.getConfig().getString(base+".lost","");
        if(recovery) {
            if(!lost.equals(relic.name())) { fail(p,"Cet autel récupère "+relic.display+" uniquement pour son ancien propriétaire."); return true; }
        } else {
            if(!owned.isEmpty()) { fail(p,"Tu possèdes déjà une relique."); return true; }
            if(!lost.isEmpty()) { fail(p,"Tu as perdu ta relique : utilise un autel de récupération."); return true; }
            if(plugin.getConfig().getBoolean("settings.unique-relics",true)) {
                String owner=plugin.getConfig().getString("relic-owners."+relic.name(),"");
                if(!owner.isEmpty()) { fail(p,"Cette relique possède déjà un propriétaire sur ce serveur."); return true; }
            }
        }

        int diamonds=plugin.getConfig().getInt(recovery?"rituals.recovery-diamonds":"rituals.initial-diamonds",recovery?24:8);
        int themed=plugin.getConfig().getInt(recovery?"rituals.recovery-theme-items":"rituals.initial-theme-items",recovery?32:16);
        int netherite=recovery?plugin.getConfig().getInt("rituals.recovery-netherite",2):0;
        List<String> missing=new ArrayList<>();
        check(p,Material.DIAMOND,diamonds,missing);
        check(p,relic.ritualMaterial,themed,missing);
        if(netherite>0) check(p,Material.NETHERITE_INGOT,netherite,missing);
        if(!missing.isEmpty()) {
            p.sendMessage(ChatColor.RED+"Matériaux manquants pour le Trial :");
            missing.forEach(s->p.sendMessage(ChatColor.GRAY+" • "+s));
            return true;
        }
        take(p,Material.DIAMOND,diamonds); take(p,relic.ritualMaterial,themed);
        if(netherite>0) take(p,Material.NETHERITE_INGOT,netherite);
        start(p,relic,recovery,altarId,altar);
        return true;
    }

    private void check(Player p,Material m,int needed,List<String> missing) {
        int have=count(p,m);
        if(have<needed) missing.add((needed-have)+"x "+pretty(m)+" (tu en as "+have+"/"+needed+")");
    }
    private int count(Player p,Material m) {
        int n=0; for(ItemStack i:p.getInventory().getStorageContents()) if(i!=null&&i.getType()==m)n+=i.getAmount(); return n;
    }
    private void take(Player p,Material m,int amount) {
        for(int i=0;i<p.getInventory().getStorageContents().length&&amount>0;i++) {
            ItemStack s=p.getInventory().getItem(i);
            if(s==null||s.getType()!=m)continue;
            int n=Math.min(amount,s.getAmount()); s.setAmount(s.getAmount()-n); amount-=n;
            if(s.getAmount()==0)p.getInventory().setItem(i,null);
        }
    }
    private String pretty(Material m){return m.name().toLowerCase(Locale.ROOT).replace('_',' ');}

    private void start(Player p,RelicType relic,boolean recovery,String id,Location altar) {
        Session s=new Session(); s.initiator=p.getUniqueId(); s.initiatorName=p.getName();
        s.relic=relic;s.recovery=recovery;s.altar=altar.clone();s.altarId=id;
        int prep=plugin.getConfig().getInt("rituals.preparation-seconds",150);
        int hunt=plugin.getConfig().getInt("rituals.hunt-seconds",180);
        s.prepEnd=System.currentTimeMillis()+prep*1000L;
        List<Player> nearby=new ArrayList<>();
        double radius=plugin.getConfig().getDouble("rituals.activation-radius",40);
        for(Player other:altar.getWorld().getPlayers()) if(other!=p&&other.getLocation().distanceSquared(altar)<=radius*radius) nearby.add(other);
        for(Player hunter:nearby){s.hunters.add(hunter.getUniqueId());s.objectives.put(hunter.getUniqueId(),"KILL_INITIATOR");}
        String type=plugin.getConfig().getString("rituals.trial-type","KILL_PLAYER").toUpperCase(Locale.ROOT);
        if(!List.of("KILL_PLAYER","KILL_MULTIPLE","SURVIVE","KILL_INITIATOR").contains(type))type="KILL_PLAYER";
        if(type.equals("KILL_INITIATOR")||nearby.isEmpty())type="SURVIVE";
        s.objective=type;
        if(type.equals("KILL_PLAYER")) {
            Player target=nearby.get(new Random().nextInt(nearby.size()));s.target=target.getUniqueId();s.targetName=target.getName();
        }
        s.required=Math.max(1,Math.min(plugin.getConfig().getInt("rituals.trial-kills",2),nearby.size()));
        s.objectives.put(p.getUniqueId(),type);
        active=s;
        Bukkit.broadcastMessage(ChatColor.DARK_PURPLE.toString()+ChatColor.BOLD+"UN RITUAL A ÉTÉ ACTIVÉ !");
        Bukkit.broadcastMessage(ChatColor.GOLD+p.getName()+" tente d'obtenir "+relic.display+" à "+altar.getBlockX()+" "+altar.getBlockY()+" "+altar.getBlockZ()+". Préparation : "+prep+" secondes.");
        sendObjectives(s);
        p.getWorld().playSound(altar,Sound.ENTITY_ENDER_DRAGON_GROWL,1f,.8f);
        new BukkitRunnable(){ @Override public void run(){ if(active!=s){cancel();return;} tick(s,hunt); } }.runTaskTimer(plugin,20L,20L);
    }
    private void sendObjectives(Session s) {
        for(var entry:s.objectives.entrySet()) {
            Player p=Bukkit.getPlayer(entry.getKey());if(p==null)continue;
            String msg;
            if(entry.getValue().equals("KILL_PLAYER"))msg="OBJECTIF : élimine "+(s.targetName==null?"ta cible":s.targetName);
            else if(entry.getValue().equals("KILL_MULTIPLE"))msg="OBJECTIF : élimine "+s.required+" chasseurs";
            else if(entry.getValue().equals("KILL_INITIATOR"))msg="OBJECTIF : élimine "+s.initiatorName;
            else msg="OBJECTIF : SURVIS à la chasse";
            p.sendTitle(ChatColor.RED.toString()+ChatColor.BOLD+msg,ChatColor.GRAY+"L'objectif commence après la préparation.",10,70,20);
            p.sendMessage(ChatColor.RED+msg);
        }
    }
    private void tick(Session s,int huntSeconds) {
        if(active!=s)return;
        Player init=Bukkit.getPlayer(s.initiator);
        if(init==null){end(false,"L'initiateur a quitté le serveur.");return;}
        long now=System.currentTimeMillis();
        if(s.phase==Phase.PREPARATION) {
            double protect=plugin.getConfig().getDouble("rituals.protect-radius",12);
            if(init.getLocation().distanceSquared(s.altar)>protect*protect){end(false,"L'initiateur a quitté la zone de préparation.");return;}
            long left=Math.max(0,(s.prepEnd-now+999)/1000);
            init.sendActionBar(ChatColor.LIGHT_PURPLE+"Préparation du Ritual : "+left+"s");
            if(left==0) {
                s.phase=Phase.HUNT;s.huntEnd=now+huntSeconds*1000L;
                Bukkit.broadcastMessage(ChatColor.RED.toString()+ChatColor.BOLD+"LA CHASSE COMMENCE !");
                sendObjectives(s);
                init.getWorld().playSound(init.getLocation(),Sound.ENTITY_WITHER_SPAWN,.7f,1f);
            }
        } else {
            long left=Math.max(0,(s.huntEnd-now+999)/1000);
            init.sendActionBar(ChatColor.RED+"Ritual Hunt : "+left+"s");
            for(UUID id:s.hunters){Player h=Bukkit.getPlayer(id);if(h!=null)h.sendActionBar(ChatColor.RED+"Ritual Hunt : "+left+"s");}
            if(left==0){if(s.objective.equals("SURVIVE"))end(true,null);else end(false,"Le temps est écoulé.");}
        }
    }

    public void onDeath(PlayerDeathEvent e) {
        Player victim=e.getEntity(),killer=victim.getKiller();
        // Losing an owned relic creates a recovery altar requirement.
        String base="players."+victim.getUniqueId();
        String owned=plugin.getConfig().getString(base+".owned","");
        if(!owned.isEmpty()) {
            e.getDrops().removeIf(item->plugin.relicType(item)!=null);
            plugin.getConfig().set(base+".owned",null);plugin.getConfig().set(base+".lost",owned);
            plugin.getConfig().set("relic-owners."+owned,null);plugin.saveConfig();
        }
        Session s=active;if(s==null)return;
        if(victim.getUniqueId().equals(s.initiator) && s.phase==Phase.PREPARATION){end(false,s.initiatorName+" est mort pendant la préparation.");return;}
        if(s.phase!=Phase.HUNT)return;
        if(victim.getUniqueId().equals(s.initiator)) {
            boolean hunterWon=killer!=null&&s.hunters.contains(killer.getUniqueId());
            end(false,s.initiatorName+" a été vaincu.");
            if(hunterWon) killer.sendTitle(ChatColor.GREEN+"TRIAL COMPLETE","Tu as vaincu l'initiateur.",10,60,20);
        } else if(s.hunters.contains(victim.getUniqueId())&&killer!=null&&killer.getUniqueId().equals(s.initiator)) {
            if(s.objective.equals("KILL_PLAYER")&&victim.getUniqueId().equals(s.target))end(true,null);
            else if(s.objective.equals("KILL_MULTIPLE")&&++s.progress>=s.required)end(true,null);
            else initProgress(s);
        } else if(s.objective.equals("KILL_PLAYER")&&victim.getUniqueId().equals(s.target)) {
            Player init=Bukkit.getPlayer(s.initiator);
            if(!s.hunters.isEmpty()) {
                Player next=s.hunters.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).filter(Player::isOnline).findFirst().orElse(null);
                if(next!=null){s.target=next.getUniqueId();s.targetName=next.getName();if(init!=null)init.sendMessage(ChatColor.GOLD+"Nouvelle cible : "+s.targetName);}
                else {s.objective="SURVIVE";if(init!=null)init.sendMessage(ChatColor.GOLD+"Plus de cible : survis à la chasse.");}
            } else s.objective="SURVIVE";
        }
    }
    private void initProgress(Session s){Player p=Bukkit.getPlayer(s.initiator);if(p!=null)p.sendActionBar(ChatColor.GOLD+"Progression : "+s.progress+"/"+s.required);}
    public void onQuit(Player p) {
        Session s=active;if(s==null)return;
        if(p.getUniqueId().equals(s.initiator))end(false,"L'initiateur a quitté le serveur.");
        else if(s.phase==Phase.HUNT&&s.target!=null&&s.target.equals(p.getUniqueId())){s.objective="SURVIVE";Player init=Bukkit.getPlayer(s.initiator);if(init!=null)init.sendMessage(ChatColor.GOLD+"Ta cible a quitté le serveur : survis à la chasse.");}
    }
    private void end(boolean success,String reason) {
        Session s=active;if(s==null)return;active=null;
        if(success) {
            Player p=Bukkit.getPlayer(s.initiator);
            if(p!=null){plugin.grantRelic(p,s.relic);p.sendTitle(ChatColor.GREEN.toString()+ChatColor.BOLD+"RELIQUE OBTENUE",s.relic.display,10,100,20);}
            plugin.getConfig().set("players."+s.initiator+".owned",s.relic.name());
            plugin.getConfig().set("players."+s.initiator+".lost",null);
            plugin.getConfig().set("relic-owners."+s.relic.name(),s.initiator.toString());
            Bukkit.broadcastMessage(ChatColor.GREEN+"RITUAL TERMINÉ : "+s.initiatorName+" a obtenu "+s.relic.display+" !");
        } else Bukkit.broadcastMessage(ChatColor.RED+"RITUAL ÉCHOUÉ : "+(reason==null?"échec":reason));
        plugin.saveConfig();
        for(UUID id:s.objectives.keySet()){Player p=Bukkit.getPlayer(id);if(p!=null&&(!success||!id.equals(s.initiator)))p.sendTitle(ChatColor.RED+"TRIAL TERMINÉ",success?"L'initiateur a réussi.":"Le Ritual a échoué.",10,60,20);}
    }
    private void fail(Player p,String msg){p.sendMessage(ChatColor.RED+msg);p.sendActionBar(ChatColor.RED+msg);}
}
