package com.relicsritualspaper;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.bukkit.scoreboard.Team;
import org.bukkit.GameMode;

public final class AbilityManager {
    private final RelicsPlugin plugin;
    private final CooldownManager cooldowns;
    public AbilityManager(RelicsPlugin plugin,CooldownManager cooldowns){this.plugin=plugin;this.cooldowns=cooldowns;}

    public void activate(Player p,RelicType relic,boolean secondary){
        String id=id(relic,secondary);
        boolean creativeTest = p.getGameMode()==GameMode.CREATIVE;
        boolean showActionbar = plugin.getConfig().getBoolean("settings.cooldown-actionbar",true);
        if(!creativeTest && cooldowns.active(p.getUniqueId(),id)){
            long seconds=(cooldowns.remaining(p.getUniqueId(),id)+999)/1000;
            if(showActionbar)p.sendActionBar("§c"+name(relic,secondary)+" ready in "+seconds+"s");
            return;
        }
        if(!perform(p,relic,secondary))return;
        if(!creativeTest)cooldowns.start(p.getUniqueId(),id,Math.max(1,plugin.getConfig().getInt("abilities."+id+".cooldown",10)));
        if(showActionbar)p.sendActionBar("§a"+name(relic,secondary)+" §7used!");
    }
    private String id(RelicType r,boolean s){return switch(r){
        case INFERNO_CORE->s?"infernal-dash":"flame-burst";case TIDAL_HEART->s?"ocean-protection":"tidal-wave";
        case STORM_SIGIL->s?"lightning-dash":"thunderstrike";case EARTHEN_HEART->s?"stone-guard":"earthquake";
        case FROST_CROWN->s?"frozen-prison":"frost-nova";case SHADOW_ESSENCE->s?"void-pulse":"shadow-step";
        case CELESTIAL_LIGHT->s?"divine-protection":"radiant-burst";case NATURES_SOUL->s?"natural-regeneration":"natures-wrath";};}
    private String name(RelicType r,boolean s){return s?r.secondaryAbility():r.primaryAbility();}
    private double cfg(String id,String key,double fallback){return plugin.getConfig().getDouble("abilities."+id+"."+key,fallback);}
    private boolean perform(Player p,RelicType r,boolean s){
        switch(r){
            case INFERNO_CORE->{if(!s)burst(p,"flame-burst",4,5,Particle.FLAME,Sound.ENTITY_BLAZE_SHOOT);else dash(p,"infernal-dash",4,Particle.FLAME);}
            case TIDAL_HEART->{if(!s)wave(p);else protect(p,"ocean-protection",PotionEffectType.RESISTANCE,5);}
            case STORM_SIGIL->{if(!s)return strike(p);else dash(p,"lightning-dash",4,Particle.ELECTRIC_SPARK);}
            case EARTHEN_HEART->{if(!s)burst(p,"earthquake",5,5,Particle.CRIT,Sound.BLOCK_STONE_BREAK);else protect(p,"stone-guard",PotionEffectType.RESISTANCE,5);}
            case FROST_CROWN->{if(!s)frost(p);else return freeze(p);}
            case SHADOW_ESSENCE->{if(!s)return shadowStep(p);else burst(p,"void-pulse",5,4,Particle.PORTAL,Sound.ENTITY_ENDERMAN_TELEPORT);}
            case CELESTIAL_LIGHT->{if(!s)burst(p,"radiant-burst",5,4,Particle.END_ROD,Sound.BLOCK_BEACON_POWER_SELECT);else protect(p,"divine-protection",PotionEffectType.RESISTANCE,5);}
            case NATURES_SOUL->{if(!s)roots(p);else{protect(p,"natural-regeneration",PotionEffectType.REGENERATION,6);p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,40,0));}}
        }return true;
    }
    private void burst(Player p,String id,double radius,double damage,Particle particle,Sound sound){
        radius=cfg(id,"radius",radius);damage=cfg(id,"damage",damage);
        Location center=p.getLocation().add(0,1,0);
        p.getWorld().spawnParticle(particle,center,45,radius/2,.7,radius/2,.05);
        p.getWorld().playSound(p.getLocation(),sound,1,1);
        for(Entity e:p.getWorld().getNearbyEntities(center,radius,radius,radius))
            if(e instanceof LivingEntity target&&canAffect(p,target))damage(p,target,damage);
    }
    private void dash(Player p,String id,double damage,Particle particle){
        Vector dir=p.getLocation().getDirection().normalize();
        p.setVelocity(dir.multiply(1.25).setY(Math.max(.15,dir.getY()*.5)));
        p.getWorld().spawnParticle(particle,p.getLocation(),35,.5,.5,.5,.1);
        p.getWorld().playSound(p.getLocation(),Sound.ENTITY_BLAZE_SHOOT,1,1.4f);
        for(Entity e:p.getNearbyEntities(2.5,2.5,2.5))if(e instanceof LivingEntity t&&canAffect(p,t))damage(p,t,cfg(id,"damage",damage));
    }
    private void wave(Player p){
        Vector dir=p.getLocation().getDirection().normalize();Location start=p.getLocation().add(0,1,0);
        for(int i=1;i<=cfg("tidal-wave","range",9);i++){
            Location point=start.clone().add(dir.clone().multiply(i));
            p.getWorld().spawnParticle(Particle.SPLASH,point,18,.8,.4,.8,.1);
            for(Entity e:p.getWorld().getNearbyEntities(point,1.2,1.2,1.2))
                if(e instanceof LivingEntity t&&canAffect(p,t)){damage(p,t,cfg("tidal-wave","damage",4));t.setVelocity(dir.clone().multiply(.7).setY(.2));}
        }p.getWorld().playSound(p.getLocation(),Sound.ENTITY_DOLPHIN_SPLASH,1,.8f);
    }
    private void protect(Player p,String id,PotionEffectType effect,int seconds){
        int duration=plugin.getConfig().getInt("abilities."+id+".duration-seconds",seconds);
        p.addPotionEffect(new PotionEffect(effect,duration*20,1));
        p.getWorld().spawnParticle(Particle.ENCHANT,p.getLocation().add(0,1,0),35,.8,1,.8,.5);
        p.getWorld().playSound(p.getLocation(),Sound.ITEM_TOTEM_USE,.7f,1.5f);
    }
    private boolean strike(Player p){
        double range=cfg("thunderstrike","range",18);LivingEntity bestTarget=null;double best=range;
        for(Entity e:p.getNearbyEntities(range,range,range))if(e instanceof LivingEntity t&&canAffect(p,t)&&p.hasLineOfSight(t)){
            Vector to=t.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector());
            if(p.getEyeLocation().getDirection().normalize().dot(to.normalize())>.94&&to.length()<best){best=to.length();bestTarget=t;}
        }
        if(bestTarget==null){p.sendMessage("§cNo target in sight.");return false;}
        bestTarget.getWorld().strikeLightningEffect(bestTarget.getLocation());damage(p,bestTarget,cfg("thunderstrike","damage",6));return true;
    }
    private void frost(Player p){
        burst(p,"frost-nova",5,3,Particle.SNOWFLAKE,Sound.BLOCK_GLASS_BREAK);
        for(Entity e:p.getNearbyEntities(5,5,5))if(e instanceof LivingEntity t&&canAffect(p,t))t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,50,1));
    }
    private boolean freeze(Player p){
        for(Entity e:p.getNearbyEntities(12,8,12))if(e instanceof LivingEntity t&&canAffect(p,t)&&p.hasLineOfSight(t)){
            int duration=plugin.getConfig().getInt("abilities.frozen-prison.duration-seconds",2);
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,duration*20,4));
            t.getWorld().spawnParticle(Particle.SNOWFLAKE,t.getLocation().add(0,1,0),40,.6,1,.6,.05);return true;
        }p.sendMessage("§cNo nearby target.");return false;
    }
    private boolean shadowStep(Player p){
        int range=(int)cfg("shadow-step","range",8);
        var block=p.getTargetBlockExact(range);
        Location dest=block==null?p.getLocation().clone().add(p.getLocation().getDirection().multiply(5)):block.getLocation().add(0,1,0);
        if(!dest.getBlock().isPassable()||!dest.clone().add(0,1,0).getBlock().isPassable()){p.sendMessage("§cNo safe destination.");return false;}
        Location from=p.getLocation().clone();dest.setDirection(from.getDirection());p.teleport(dest);
        p.getWorld().spawnParticle(Particle.PORTAL,from.add(0,1,0),35,.5,.8,.5,.2);
        p.getWorld().playSound(dest,Sound.ENTITY_ENDERMAN_TELEPORT,1,1);return true;
    }

    private boolean canAffect(Player source,LivingEntity target) {
        if(target==source)return false;
        if(!(target instanceof Player victim))return true;
        if(victim.getGameMode()==GameMode.CREATIVE||victim.getGameMode()==GameMode.SPECTATOR||!victim.getWorld().getPVP())return false;
        if(plugin.getConfig().getBoolean("settings.prevent-friendly-fire",true)) {
            Team a=source.getServer().getScoreboardManager().getMainScoreboard().getEntryTeam(source.getName());
            Team b=source.getServer().getScoreboardManager().getMainScoreboard().getEntryTeam(victim.getName());
            if(a!=null&&b!=null&&a.getName().equals(b.getName()))return false;
        }
        return true;
    }

    private void damage(Player source,LivingEntity target,double amount) {
        if(!canAffect(source,target))return;
        target.damage(amount,source);
    }

    private void roots(Player p){
        burst(p,"natures-wrath",5,3,Particle.HAPPY_VILLAGER,Sound.BLOCK_ROOTED_DIRT_BREAK);
        for(Entity e:p.getNearbyEntities(5,3,5))if(e instanceof LivingEntity t&&canAffect(p,t))t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,50,2));
    }
}