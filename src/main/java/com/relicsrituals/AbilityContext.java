package com.relicsrituals.ability;

import com.relicsrituals.data.PlayerData;
import com.relicsrituals.util.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Everything an ability implementation needs, plus helper methods (targeting, push, particles...). */
public final class AbilityContext {
    public final ServerPlayer player;
    public final ServerLevel level;
    public final AbilityId id;
    public final AbilityParams p;
    public final PlayerData data;
    public final EffectsManager fx;
    public final long tick;

    public AbilityContext(ServerPlayer player, ServerLevel level, AbilityId id, AbilityParams p,
                          PlayerData data, EffectsManager fx, long tick) {
        this.player = player;
        this.level = level;
        this.id = id;
        this.p = p;
        this.data = data;
        this.fx = fx;
        this.tick = tick;
    }

    public Vec3 look() {
        return player.getLookAngle();
    }

    public Vec3 eye() {
        return player.getEyePosition();
    }

    /** Living entity under the crosshair within range (blocked by walls), or null. */
    public LivingEntity targetEntity(double range) {
        Vec3 from = eye();
        Vec3 to = from.add(look().scale(range));
        AABB box = player.getBoundingBox().expandTowards(look().scale(range)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, from, to, box,
                e -> e instanceof LivingEntity && e != player && !e.isSpectator() && e.isPickable(), range * range);
        if (hit == null) return null;
        BlockHitResult b = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (b.getType() != HitResult.Type.MISS
                && b.getLocation().distanceToSqr(from) < hit.getLocation().distanceToSqr(from)) return null;
        return (LivingEntity) hit.getEntity();
    }

    /** Point where the crosshair hits a block, or the end of the range. */
    public Vec3 targetPoint(double range) {
        Vec3 from = eye();
        Vec3 to = from.add(look().scale(range));
        BlockHitResult b = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return b.getType() == HitResult.Type.MISS ? to : b.getLocation();
    }

    public List<LivingEntity> nearby(double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand)
                        && e.distanceTo(player) <= radius);
    }

    public void push(LivingEntity e, Vec3 from, double strength, double lift) {
        Vec3 d = e.position().subtract(from);
        Vec3 h = new Vec3(d.x, 0, d.z);
        h = h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : h.normalize();
        e.setDeltaMovement(h.x * strength, lift, h.z * strength);
        e.hurtMarked = true;
    }

    public void pull(LivingEntity e, Vec3 to, double strength, double lift) {
        Vec3 d = to.subtract(e.position());
        Vec3 h = new Vec3(d.x, 0, d.z);
        h = h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 0) : h.normalize();
        e.setDeltaMovement(h.x * strength, lift, h.z * strength);
        e.hurtMarked = true;
    }

    public void damage(LivingEntity target, double amount) {
        if (amount <= 0) return;
        target.hurtServer(level, level.damageSources().indirectMagic(player, player), (float) amount);
    }

    /** Particles are skipped if the owner disabled them in /settings. */
    public <T extends ParticleOptions> void particles(T type, Vec3 pos, int count, double spread, double speed) {
        if (!data.particles) return;
        level.sendParticles(type, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
    }

    public void sound(SoundEvent s, Vec3 pos, float volume, float pitch) {
        if (!data.sounds) return;
        level.playSound(null, pos.x, pos.y, pos.z, s, SoundSource.PLAYERS, volume, pitch);
    }

    public void sound(Holder<SoundEvent> s, Vec3 pos, float volume, float pitch) {
        sound(s.value(), pos, volume, pitch);
    }

    public void fail(String message) {
        Msg.actionBar(player, Component.literal(message).withStyle(ChatFormatting.RED));
    }

    public void info(String message) {
        Msg.actionBar(player, Component.literal(message).withStyle(ChatFormatting.AQUA));
    }
}
