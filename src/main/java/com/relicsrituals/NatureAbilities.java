package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Nature Relic: Root Trap, Vine Whip. */
public final class NatureAbilities {
    private NatureAbilities() {}

    public static boolean use(AbilityContext c) {
        LivingEntity t = c.targetEntity(c.p.range());
        if (t == null) {
            c.fail("No target in sight.");
            return false;
        }
        if (c.id == com.relicsrituals.ability.AbilityId.ROOT_TRAP) {
            // Slowness this high means the target cannot walk (they can still hop in place).
            t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) c.p.durationTicks(), 10));
            c.particles(ParticleTypes.HAPPY_VILLAGER, t.position().add(0, 0.5, 0), 40, 0.5, 0.05);
            c.sound(SoundEvents.GRASS_BREAK, t.position(), 1.0f, 0.6f);
            return true;
        }
        if (c.id == com.relicsrituals.ability.AbilityId.VINE_WHIP) {
            c.pull(t, c.player.position(), c.p.power(), 0.25);
            c.particles(ParticleTypes.HAPPY_VILLAGER, t.position().add(0, 1, 0), 25, 0.4, 0.05);
            c.sound(SoundEvents.GRASS_BREAK, t.position(), 1.0f, 1.2f);
            return true;
        }
        return false;
    }
}
