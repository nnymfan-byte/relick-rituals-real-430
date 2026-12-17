package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Echo Relic: Sonic Pulse, Echo Scan. */
public final class EchoAbilities {
    private EchoAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case SONIC_PULSE -> pulse(c);
            case ECHO_SCAN -> scan(c);
            default -> false;
        };
    }

    private static boolean pulse(AbilityContext c) {
        Vec3 look = c.look();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 origin = c.player.position();
        for (LivingEntity e : c.nearby(c.p.range())) {
            Vec3 to = e.position().subtract(origin);
            Vec3 toFlat = new Vec3(to.x, 0, to.z);
            if (toFlat.lengthSqr() < 1.0E-4) continue;
            if (toFlat.normalize().dot(flat) < 0.5) continue; // only in front of the player (cone)
            c.push(e, origin, c.p.power(), 0.35);
            c.damage(e, c.p.damage());
        }
        for (int i = 1; i <= 6; i++) {
            c.particles(ParticleTypes.SONIC_BOOM, c.eye().add(look.scale(i * 2.0)), 1, 0, 0);
        }
        c.sound(SoundEvents.WARDEN_SONIC_BOOM, origin, 1.0f, 1.2f);
        return true;
    }

    private static boolean scan(AbilityContext c) {
        int found = 0;
        for (LivingEntity e : c.nearby(c.p.range())) {
            if (e instanceof ServerPlayer) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) c.p.durationTicks(), 0));
                found++;
            }
        }
        c.particles(ParticleTypes.SCULK_SOUL, c.player.position().add(0, 1, 0), 30, 1.0, 0.05);
        c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, c.player.position(), 1.0f, 0.5f);
        c.info(found == 0 ? "Echo Scan: nobody nearby." : "Echo Scan: " + found + " player(s) revealed.");
        return true;
    }
}
