package com.relicsritualspaper;

import java.util.UUID;

public final class CooldownManager {
    private final RelicDatabase database;

    public CooldownManager(RelicDatabase database) {
        this.database=database;
    }

    public boolean active(UUID player,String ability) {
        return database.getCooldownExpiry(player,ability)>System.currentTimeMillis();
    }

    public long remaining(UUID player,String ability) {
        return Math.max(0,database.getCooldownExpiry(player,ability)-System.currentTimeMillis());
    }

    public void start(UUID player,String ability,int seconds) {
        database.setCooldownExpiry(player,ability,System.currentTimeMillis()+seconds*1000L);
    }
}
