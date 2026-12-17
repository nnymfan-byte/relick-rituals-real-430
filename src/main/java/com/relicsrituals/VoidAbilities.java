package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import net.minecraft.world.phys.AABB;

/** Void Relic: Void Dash, Void Step. */
public final class VoidAbilities {
    private VoidAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case VOID_DASH -> dash(c);
            case VOID_STEP -> step(c);
            default -> false;
        };
    }

    /** Shared by Void Dash and Time Dash. */
    public static boolean dash(AbilityContext c) {
        Vec3 look = c.look();
        Vec3 v = new Vec3(look.x, Math.max(look.y * 0.6, 0.15), look.z).normalize().scale(c.p.power());
        ServerPlayer p = c.player;
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.fallDistance = 0;
        c.particles(ParticleTypes.PORTAL, p.position().add(0, 1, 0), 40, 0.4, 0.3);
        c.sound(SoundEvents.ENDERMAN_TELEPORT, p.position(), 1.0f, 1.2f);
        return true;
    }

    private static boolean step(AbilityContext c) {
        ServerPlayer p = c.player;
        Vec3 look = c.look();
        Vec3 eye = c.eye();
        Vec3 end = c.targetPoint(c.p.range());
        Vec3 dir = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 destEye = end.distanceToSqr(eye) < c.p.range() * c.p.range() - 0.01 ? end.subtract(dir.scale(0.7)) : end;
        Vec3 feet = destEye.subtract(0, p.getEyeHeight(), 0);
        Vec3 delta = feet.subtract(p.position());
        AABB moved = p.getBoundingBox().move(delta);
        if (!c.level.noCollision(p, moved)) {
            delta = delta.add(0, 1, 0);
            moved = p.getBoundingBox().move(delta);
            if (!c.level.noCollision(p, moved)) {
                c.fail("No room to step there.");
                return false;
            }
        }
        Vec3 from = p.position();
        c.particles(ParticleTypes.PORTAL, from.add(0, 1, 0), 40, 0.4, 0.3);
        Vec3 to = from.add(delta);
        p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        c.particles(ParticleTypes.REVERSE_PORTAL, to.add(0, 1, 0), 40, 0.4, 0.3);
        c.sound(SoundEvents.ENDERMAN_TELEPORT, to, 1.0f, 0.9f);
        return true;
    }
}
