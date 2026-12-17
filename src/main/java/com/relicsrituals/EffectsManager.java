package com.relicsrituals.ability;

import com.relicsrituals.RelicsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * All temporary world state created by abilities: zones, ice walls, clones, freezes, marks, counters.
 * Everything has an end time, and shutdown() cleans up so nothing stays forever.
 */
public final class EffectsManager {
    public enum ZoneKind { FROST, FIRE }

    private record Zone(ResourceKey<Level> dim, Vec3 center, double radius, long end, UUID owner,
                        ZoneKind kind, double damage, int amp) {}
    private record TempBlock(ResourceKey<Level> dim, BlockPos pos, long end) {}
    private record Clone(ResourceKey<Level> dim, UUID entity, long end) {}
    private record Trail(long end, double radius, double damage) {}
    private record Mark(UUID owner, long end, double power) {}
    private record Counter(long end, double power) {}

    private final List<Zone> zones = new ArrayList<>();
    private final List<TempBlock> tempBlocks = new ArrayList<>();
    private final List<Clone> clones = new ArrayList<>();
    private final Map<UUID, Trail> trails = new HashMap<>();
    private final Map<UUID, Long> frozen = new HashMap<>();
    private final Map<UUID, Mark> marks = new HashMap<>();
    private final Map<UUID, Counter> counters = new HashMap<>();
    private boolean applyingBonus;

    // ---------- registration of effects ----------
    public void addZone(ServerLevel lvl, Vec3 center, double radius, long end, UUID owner, ZoneKind kind, double damage, int amp) {
        zones.add(new Zone(lvl.dimension(), center, radius, end, owner, kind, damage, amp));
    }

    public void startTrail(UUID owner, long end, double radius, double damage) {
        trails.put(owner, new Trail(end, radius, damage));
    }

    public void freeze(UUID id, long endTick) {
        frozen.put(id, endTick);
    }

    public boolean isFrozen(UUID id) {
        return frozen.containsKey(id);
    }

    public void mark(UUID target, UUID owner, long end, double power) {
        marks.put(target, new Mark(owner, end, power));
    }

    public void startCounter(UUID player, long end, double power) {
        counters.put(player, new Counter(end, power));
    }

    public void addClone(ServerLevel lvl, ArmorStand stand, long end) {
        clones.add(new Clone(lvl.dimension(), stand.getUUID(), end));
    }

    public boolean isClone(UUID id) {
        for (Clone c : clones) if (c.entity().equals(id)) return true;
        return false;
    }

    public boolean buildIceWall(ServerPlayer p, ServerLevel lvl, long end) {
        Vec3 look = p.getLookAngle();
        Vec3 h = new Vec3(look.x, 0, look.z);
        h = h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : h.normalize();
        Vec3 right = new Vec3(-h.z, 0, h.x);
        Vec3 base = p.position().add(h.scale(3));
        int placed = 0;
        for (int w = -2; w <= 2; w++) {
            for (int y = 0; y < 3; y++) {
                BlockPos pos = BlockPos.containing(base.add(right.scale(w)).add(0, y, 0));
                if (lvl.getBlockState(pos).isAir()) {
                    lvl.setBlock(pos, Blocks.PACKED_ICE.defaultBlockState(), 3);
                    tempBlocks.add(new TempBlock(lvl.dimension(), pos, end));
                    placed++;
                }
            }
        }
        return placed > 0;
    }

    // ---------- combat hooks ----------
    /** ALLOW_DAMAGE: return false to cancel the hit. */
    public boolean allowDamage(LivingEntity victim, DamageSource src) {
        Entity attacker = src.getEntity();
        if (attacker != null && frozen.containsKey(attacker.getUUID())) return false; // time is stopped for them

        if (victim instanceof ServerPlayer vp && attacker instanceof LivingEntity la && la != vp) {
            Counter c = counters.remove(vp.getUUID());
            if (c != null) {
                Vec3 d = la.position().subtract(vp.position());
                Vec3 h = new Vec3(d.x, 0, d.z);
                h = h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : h.normalize();
                la.setDeltaMovement(h.x * c.power(), 0.45, h.z * c.power());
                la.hurtMarked = true;
                ServerLevel lvl = (ServerLevel) vp.level();
                lvl.playSound(null, vp.getX(), vp.getY(), vp.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 0.8f);
                lvl.sendParticles(ParticleTypes.CRIT, vp.getX(), vp.getY() + 1, vp.getZ(), 20, 0.5, 0.5, 0.5, 0.2);
                vp.displayClientMessage(Component.literal("Countered!"), true);
                return false;
            }
        }
        return true;
    }

    /** AFTER_DAMAGE: Blood Mark bonus damage. */
    public void afterDamage(LivingEntity victim, DamageSource src, float taken) {
        if (applyingBonus) return;
        Mark m = marks.get(victim.getUUID());
        if (m == null) return;
        Entity att = src.getEntity();
        if (att == null || !att.getUUID().equals(m.owner())) return;
        float extra = (float) (taken * m.power());
        if (extra < 0.1f) return;
        applyingBonus = true;
        try {
            victim.invulnerableTime = 0;
            victim.hurtServer((ServerLevel) victim.level(), src, extra);
        } finally {
            applyingBonus = false;
        }
    }

    // ---------- ticking ----------
    public void tick(MinecraftServer server) {
        long now = server.getTickCount();

        frozen.entrySet().removeIf(e -> now >= e.getValue());
        marks.entrySet().removeIf(e -> now >= e.getValue().end());
        counters.entrySet().removeIf(e -> now >= e.getValue().end());

        // fire trails spawn small burning zones behind the owner
        Iterator<Map.Entry<UUID, Trail>> ti = trails.entrySet().iterator();
        while (ti.hasNext()) {
            var e = ti.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(e.getKey());
            Trail t = e.getValue();
            if (now >= t.end() || owner == null || !owner.isAlive()) {
                ti.remove();
                continue;
            }
            if (now % 5 == 0) {
                zones.add(new Zone(owner.level().dimension(), owner.position(), t.radius(), now + 60,
                        owner.getUUID(), ZoneKind.FIRE, t.damage(), 0));
            }
        }

        // zones
        Iterator<Zone> zi = zones.iterator();
        while (zi.hasNext()) {
            Zone z = zi.next();
            if (now >= z.end()) {
                zi.remove();
                continue;
            }
            ServerLevel lvl = server.getLevel(z.dim());
            if (lvl == null) continue;
            if (now % 5 == 0) {
                var particle = z.kind() == ZoneKind.FROST ? ParticleTypes.SNOWFLAKE : ParticleTypes.FLAME;
                lvl.sendParticles(particle, z.center().x, z.center().y + 0.2, z.center().z, 6,
                        z.radius() * 0.5, 0.1, z.radius() * 0.5, 0.01);
            }
            if (now % 10 == 0) {
                double r = z.radius();
                AABB box = new AABB(z.center().x - r, z.center().y - 1, z.center().z - r,
                        z.center().x + r, z.center().y + 2.5, z.center().z + r);
                for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, box,
                        le -> le.isAlive() && !le.isSpectator() && !(le instanceof ArmorStand) && !le.getUUID().equals(z.owner()))) {
                    if (z.kind() == ZoneKind.FROST) {
                        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.SLOWNESS, 30, z.amp()));
                    } else {
                        e.setRemainingFireTicks(60);
                        e.hurtServer(lvl, lvl.damageSources().inFire(), (float) (z.damage() / 2.0));
                    }
                }
            }
        }

        // ice walls melt
        Iterator<TempBlock> bi = tempBlocks.iterator();
        while (bi.hasNext()) {
            TempBlock b = bi.next();
            if (now >= b.end()) {
                restore(server, b);
                bi.remove();
            }
        }

        // clones disappear
        Iterator<Clone> ci = clones.iterator();
        while (ci.hasNext()) {
            Clone c = ci.next();
            if (now >= c.end()) {
                discardClone(server, c);
                ci.remove();
            }
        }
    }

    private void restore(MinecraftServer server, TempBlock b) {
        ServerLevel lvl = server.getLevel(b.dim());
        if (lvl != null && lvl.getBlockState(b.pos()).is(Blocks.PACKED_ICE)) {
            lvl.setBlock(b.pos(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private void discardClone(MinecraftServer server, Clone c) {
        ServerLevel lvl = server.getLevel(c.dim());
        if (lvl == null) return;
        Entity e = lvl.getEntity(c.entity());
        if (e != null) e.discard();
    }

    /** Clean everything (server stopping, or /relic reload). */
    public void shutdown(MinecraftServer server) {
        for (TempBlock b : tempBlocks) restore(server, b);
        for (Clone c : clones) discardClone(server, c);
        tempBlocks.clear();
        clones.clear();
        zones.clear();
        trails.clear();
        frozen.clear();
        marks.clear();
        counters.clear();
    }

    /** Player left or died: release time-stop and counters. */
    public void clearPlayer(UUID id) {
        frozen.remove(id);
        counters.remove(id);
        trails.remove(id);
    }
}
