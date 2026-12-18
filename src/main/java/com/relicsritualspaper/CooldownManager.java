package com.relicsritualspaper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CooldownManager {
    private final Map<String,Long> ends=new HashMap<>();
    private String key(UUID player,String ability){return player+":"+ability;}
    public boolean active(UUID player,String ability){return ends.getOrDefault(key(player,ability),0L)>System.currentTimeMillis();}
    public long remaining(UUID player,String ability){return Math.max(0,ends.getOrDefault(key(player,ability),0L)-System.currentTimeMillis());}
    public void start(UUID player,String ability,int seconds){ends.put(key(player,ability),System.currentTimeMillis()+seconds*1000L);}
}