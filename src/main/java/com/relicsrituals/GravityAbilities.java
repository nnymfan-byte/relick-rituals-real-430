package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Gravity Relic: Gravity Pull, Gravity Burst. */
public final class GravityAbilities {
    private GravityAbilities() {}

    public static boolean use(AbilityContext c) {
        Vec3 origin = c.player.position();
        boolean pull = c.id == com.relicsrituals.ability.AbilityId.GRAVITY_PULL;
        if (!pull && c.id != com.relicsrituals.ability.AbilityId.GRAVITY_BURST) return false;
        for (LivingEntity e : c.nearby(c.p.range())) {
            if (pull) c.pull(e, origin, c.p.power(), 0.2);
            else c.push(e, origin, c.p.power(), 0.5);
        }
        c.particles(pull ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD,
                origin.add(0, 1, 0), 80, c.p.range() * 0.4, 0.2);
        c.sound(pull ? SoundEvents.BEACON_ACTIVATE : SoundEvents.WARDEN_SONIC_BOOM, origin, 1.0f, pull ? 0.6f : 1.0f);
        return true;
    }
}
