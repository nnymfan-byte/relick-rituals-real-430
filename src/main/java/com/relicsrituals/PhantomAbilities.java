package com.relicsrituals.ability.impl;

import com.relicsrituals.ability.AbilityContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Phantom Relic: Phantom Clone (decoy), Vanish. */
public final class PhantomAbilities {
    private PhantomAbilities() {}

    public static boolean use(AbilityContext c) {
        return switch (c.id) {
            case PHANTOM_CLONE -> clone(c);
            case VANISH -> vanish(c);
            default -> false;
        };
    }

    private static boolean clone(AbilityContext c) {
        ServerPlayer p = c.player;
        ArmorStand stand = new ArmorStand(c.level, p.getX(), p.getY(), p.getZ());
        stand.setShowArms(true);
        stand.setNoBasePlate(true);
        stand.setInvulnerable(true);
        stand.setCustomName(Component.literal(p.getName().getString()));
        stand.setCustomNameVisible(true);
        stand.setYRot(p.getYRot());
        stand.addTag("relics_clone");
        c.fx.addClone(c.level, stand, c.tick + c.p.durationTicks()); // register first (so cleanup code knows it)
        c.level.addFreshEntity(stand);
        c.particles(ParticleTypes.WITCH, p.position().add(0, 1, 0), 30, 0.5, 0.1);
        c.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, p.position(), 1.0f, 1.0f);
        return true;
    }

    private static boolean vanish(AbilityContext c) {
        c.player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, (int) c.p.durationTicks(), 0, false, false, true));
        c.particles(ParticleTypes.LARGE_SMOKE, c.player.position().add(0, 1, 0), 30, 0.4, 0.02);
        c.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, c.player.position(), 1.0f, 0.7f);
        return true;
    }
}
