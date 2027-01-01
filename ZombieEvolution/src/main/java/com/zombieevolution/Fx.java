package com.zombieevolution;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Shared particle shapes and sounds. */
public final class Fx {
    private Fx() {}

    public static void ring(ServerLevel level, Entity at, double radius, ParticleOptions particle) {
        int points = (int) Math.min(48, 8 + radius * 4);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            level.sendParticles(particle, at.getX() + Math.cos(a) * radius, at.getY() + 0.2,
                    at.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    public static void burst(ServerLevel level, Entity at, ParticleOptions particle, int count) {
        level.sendParticles(particle, at.getX(), at.getY() + at.getBbHeight() / 2, at.getZ(), count,
                at.getBbWidth() / 2, at.getBbHeight() / 3, at.getBbWidth() / 2, 0.08);
    }

    public static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
