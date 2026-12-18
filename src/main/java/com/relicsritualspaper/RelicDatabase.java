package com.relicsritualspaper;

import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.sql.*;
import java.util.UUID;
import java.util.logging.Level;

public final class RelicDatabase implements AutoCloseable {
    private final JavaPlugin plugin;
    private Connection connection;

    public RelicDatabase(JavaPlugin plugin) throws SQLException {
        this.plugin=plugin;
        if(!plugin.getDataFolder().exists()&&!plugin.getDataFolder().mkdirs())
            throw new SQLException("Could not create plugin data directory");
        File file=new File(plugin.getDataFolder(),"relics.db");
        connection=DriverManager.getConnection("jdbc:sqlite:"+file.getAbsolutePath());
        try(Statement statement=connection.createStatement()) {
            statement.executeUpdate("PRAGMA journal_mode=WAL");
            statement.executeUpdate("PRAGMA foreign_keys=ON");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS relic_owners (uuid TEXT PRIMARY KEY, relic_id TEXT NOT NULL, updated_at INTEGER NOT NULL)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS recovered_items (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL, item_data TEXT NOT NULL, created_at INTEGER NOT NULL, claimed INTEGER NOT NULL DEFAULT 0)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS ability_cooldowns (uuid TEXT NOT NULL, ability_id TEXT NOT NULL, expires_at INTEGER NOT NULL, PRIMARY KEY(uuid, ability_id))");
        }
    }

    public synchronized String getRelic(UUID uuid) {
        try(PreparedStatement ps=connection.prepareStatement("SELECT relic_id FROM relic_owners WHERE uuid=?")) {
            ps.setString(1,uuid.toString());
            try(ResultSet rs=ps.executeQuery()){return rs.next()?rs.getString(1):null;}
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite owner lookup failed",ex);return null;}
    }

    public synchronized void setRelic(UUID uuid,String relicId) {
        try(PreparedStatement ps=connection.prepareStatement("INSERT INTO relic_owners(uuid,relic_id,updated_at) VALUES(?,?,?) ON CONFLICT(uuid) DO UPDATE SET relic_id=excluded.relic_id,updated_at=excluded.updated_at")) {
            ps.setString(1,uuid.toString());ps.setString(2,relicId);ps.setLong(3,System.currentTimeMillis());ps.executeUpdate();
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite owner save failed",ex);}
    }

    public synchronized void removeRelic(UUID uuid) {
        try(PreparedStatement ps=connection.prepareStatement("DELETE FROM relic_owners WHERE uuid=?")) {
            ps.setString(1,uuid.toString());ps.executeUpdate();
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite owner removal failed",ex);}
    }

    public synchronized long getCooldownExpiry(UUID uuid,String abilityId) {
        try(PreparedStatement ps=connection.prepareStatement("SELECT expires_at FROM ability_cooldowns WHERE uuid=? AND ability_id=?")) {
            ps.setString(1,uuid.toString());ps.setString(2,abilityId);
            try(ResultSet rs=ps.executeQuery()) {
                if(!rs.next())return 0L;
                long expiry=rs.getLong(1);
                if(expiry<=System.currentTimeMillis()) {
                    clearCooldown(uuid,abilityId);
                    return 0L;
                }
                return expiry;
            }
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite cooldown lookup failed",ex);return 0L;}
    }

    public synchronized void setCooldownExpiry(UUID uuid,String abilityId,long expiresAt) {
        try(PreparedStatement ps=connection.prepareStatement("INSERT INTO ability_cooldowns(uuid,ability_id,expires_at) VALUES(?,?,?) ON CONFLICT(uuid,ability_id) DO UPDATE SET expires_at=excluded.expires_at")) {
            ps.setString(1,uuid.toString());ps.setString(2,abilityId);ps.setLong(3,expiresAt);ps.executeUpdate();
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite cooldown save failed",ex);}
    }

    public synchronized void clearCooldown(UUID uuid,String abilityId) {
        try(PreparedStatement ps=connection.prepareStatement("DELETE FROM ability_cooldowns WHERE uuid=? AND ability_id=?")) {
            ps.setString(1,uuid.toString());ps.setString(2,abilityId);ps.executeUpdate();
        } catch(SQLException ex){plugin.getLogger().log(Level.SEVERE,"SQLite cooldown cleanup failed",ex);}
    }

    @Override public synchronized void close() {
        if(connection!=null) try{connection.close();}catch(SQLException ex){plugin.getLogger().log(Level.WARNING,"SQLite close failed",ex);}
    }
}
