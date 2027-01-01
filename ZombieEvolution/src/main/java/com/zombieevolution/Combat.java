package com.zombieevolution;

import com.zombieevolution.entity.EvoZombie;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Heavy, sweep and spin attacks, block/parry, rage and the ten combos. */
public final class Combat {
    // Tokens: Q quick, J jump attack, H heavy, W sweep, C spin, D dodge, G grab, T throw, B block, K skill
    private record Combo(float damage, double radius, double knock, double lift) {}

    /** Same order as ComboLogic.COMBOS. */
    private static final Combo[] EFFECTS = {
            new Combo(24, 4.5, 1.5, 0.3),   // QQQQH finisher shockwave
            new Combo(14, 3, 0.3, 0.9),     // QQQH uppercut
            new Combo(18, 4, 1.0, 0.3),     // QCH bleed
            new Combo(20, 5, 1.2, 0.3),     // GTH throw slam
            new Combo(16, 4, 0.5, 0.6),     // JJJ air combo
            new Combo(22, 5, 1.4, 0.3),     // CWH whirlwind
            new Combo(26, 4, 1.0, 0.4),     // QHK infected strike
            new Combo(15, 4, 0.6, 0.2),     // WH ground attack
            new Combo(12, 3, 0.8, 0.2),     // DQ dodge counter
            new Combo(12, 3, 1.0, 0.2)};    // BQ block counter

    private static final class State {
        String keys = "";
        long last, blockStart = -100, counterUntil;
        int count;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), u -> new State()); }

    static void forget(UUID id) { STATES.remove(id); }

    /** Bonus for the first hit after a parry. */
    static float counter(ServerPlayer p, float amount) {
        State s = state(p);
        if (p.level().getGameTime() >= s.counterUntil) return amount;
        s.counterUntil = 0;
        Fx.burst(p.serverLevel(), p, ParticleTypes.ENCHANTED_HIT, 20);
        Abilities.say(p, "counter");
        return amount * 1.75f;
    }

    /** Remembers what the player likes to do; monsters read this to adapt. Old habits fade. */
    private static void remember(CompoundTag d, char key) {
        d.putInt("style_" + key, d.getInt("style_" + key) + 1);
        int total = d.getInt("style_total") + 1;
        if (total >= 60) {
            for (char c : "QJHWCDGTBK".toCharArray()) d.putInt("style_" + c, d.getInt("style_" + c) / 2);
            total /= 2;
        }
        d.putInt("style_total", total);
    }

    static void input(ServerPlayer p, char key) {
        CompoundTag d = PlayerData.get(p);
        remember(d, key);
        if (d.getInt("stage") < 2) return;
        State s = state(p);
        long now = p.level().getGameTime();
        if (now - s.last > 30) { s.keys = ""; s.count = 0; }
        s.last = now;
        s.keys = ComboLogic.push(s.keys, key);
        s.count++;
        d.putString("keys", s.keys);
        d.putLong("keysTime", now);
        int found = ComboLogic.match(s.keys);
        if (found >= 0) {
            String name = ComboLogic.COMBOS[found];
            s.keys = "";
            combo(p, name, EFFECTS[found], s.count);
        }
        Network.sync(p);
    }

    private static void combo(ServerPlayer p, String name, Combo c, int count) {
        List<LivingEntity> hit = strike(p, c.damage(), c.radius(), c.knock(), c.lift(), -1, true);
        ServerLevel level = p.serverLevel();
        MobEffectInstance effect = switch (name) {
            case "QCH" -> new MobEffectInstance(MobEffects.WITHER, 80, 1);
            case "GTH", "WH" -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2);
            case "QHK" -> new MobEffectInstance(MobEffects.POISON, 100, 1);
            case "BQ" -> new MobEffectInstance(MobEffects.WEAKNESS, 100, 0);
            default -> null;
        };
        if (effect != null) {
            for (LivingEntity t : hit) t.addEffect(new MobEffectInstance(effect));
        }
        if (name.equals("DQ")) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1));
        switch (name) {
            case "QQQQH", "CWH" -> {
                Fx.ring(level, p, c.radius(), ParticleTypes.EXPLOSION);
                Network.animate(p, Network.ANIM_SPIN);
            }
            case "QQQH", "JJJ" -> Fx.ring(level, p, 2, ParticleTypes.CLOUD);
            case "QHK" -> Fx.ring(level, p, 3, ParticleTypes.SNEEZE);
            default -> Fx.ring(level, p, 2.5, ParticleTypes.CRIT);
        }
        Fx.sound(p, ZombieEvolution.COMBO_SOUND.get(), 1f, 0.8f + Math.min(count, 5) * 0.08f);
        p.displayClientMessage(Component.translatable("combo.zombieevolution." + name.toLowerCase(Locale.ROOT), count), true);
    }

    /** minDot -1 hits all around, higher values only in front. */
    private static List<LivingEntity> strike(ServerPlayer p, float dmg, double radius, double knock, double lift, double minDot,
                               boolean bonus) {
        Vec3 look = p.getLookAngle();
        List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity t : Abilities.targets(p, p.position(), radius)) {
            Vec3 to = t.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            if (to.dot(look) < minDot || !p.hasLineOfSight(t)) continue;
            if (bonus) t.invulnerableTime = 0;
            t.hurt(p.damageSources().playerAttack(p), dmg);
            t.knockback(knock, p.getX() - t.getX(), p.getZ() - t.getZ());
            if (lift > 0) t.setDeltaMovement(t.getDeltaMovement().add(0, lift * 0.6, 0));
            t.hurtMarked = true;
            hit.add(t);
        }
        p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 6, 1, 0.3, 1, 0);
        p.level().playSound(null, p.blockPosition(), ZombieEvolution.HIT_SOUND.get(), SoundSource.PLAYERS, 0.8f, 1f);
        return hit;
    }

    static void action(ServerPlayer p, CompoundTag d, int action) {
        int stage = d.getInt("stage");
        switch (action) {
            case Network.HEAVY -> {
                if (ready(p, d, stage, 2, 20)) {
                    p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                    Network.animate(p, Network.ANIM_HEAVY);
                    strike(p, 6 + stage * 2, 3.5, 1.0, 0, 0.4, false);
                    input(p, 'H');
                }
            }
            case Network.SWEEP -> {
                if (ready(p, d, stage, 2, 15)) {
                    Network.animate(p, Network.ANIM_SWEEP);
                    strike(p, 3 + stage, 3.5, 0.6, 0.3, 0.0, false);
                    input(p, 'W');
                }
            }
            case Network.SPIN -> {
                if (ready(p, d, stage, 3, 30)) {
                    Network.animate(p, Network.ANIM_SPIN);
                    strike(p, 4 + stage, 4, 0.9, 0, -1, false);
                    input(p, 'C');
                }
            }
            case Network.BLOCK -> {
                if (ready(p, d, stage, 1, 10)) {
                    state(p).blockStart = p.level().getGameTime();
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false));
                    input(p, 'B');
                }
            }
            case Network.RAGE -> {
                if (d.getInt("rage") >= 100) {
                    d.putInt("rage", 0);
                    long end = p.level().getGameTime() + 240;
                    d.putLong("rageReady", end + 600);
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 2));
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 1));
                    p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0));
                    p.level().playSound(null, p.blockPosition(), ZombieEvolution.ROAR_SOUND.get(), SoundSource.PLAYERS, 1.5f, 0.8f);
                } else {
                    Abilities.say(p, "norage", d.getInt("rage"));
                }
            }
            default -> {}
        }
    }

    private static boolean ready(ServerPlayer p, CompoundTag d, int stage, int needed, int stamina) {
        if (stage < needed) {
            Abilities.say(p, "needstage", needed);
            return false;
        }
        if (!Abilities.spend(d, stamina)) {
            Abilities.say(p, "nostamina");
            return false;
        }
        return true;
    }

    /** Returns the damage the player should take after blocking or parrying. */
    static float defend(ServerPlayer p, LivingEntity attacker, float amount) {
        long age = p.level().getGameTime() - state(p).blockStart;
        if (age > 20) return amount;
        boolean boss = attacker instanceof EvoZombie z && z.isBoss();
        if (age <= 6) {
            state(p).counterUntil = p.level().getGameTime() + 40;
            Fx.sound(p, ZombieEvolution.PARRY_SOUND.get(), 1f, 1f);
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4));
            attacker.knockback(1.2, p.getX() - attacker.getX(), p.getZ() - attacker.getZ());
            p.serverLevel().sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.4, 0.4, 0.4, 0.2);
            p.displayClientMessage(Component.translatable("msg.zombieevolution.parry"), true);
            return boss ? amount * 0.25f : 0;
        }
        // Heavy boss hits break through an ordinary block.
        return amount * (boss && amount > 12 ? 0.75f : 0.4f);
    }

    static void addRage(ServerPlayer p, float damage) {
        CompoundTag d = PlayerData.get(p);
        if (d.getInt("stage") < 2 || p.level().getGameTime() < d.getLong("rageReady")) return;
        d.putInt("rage", Math.min(100, d.getInt("rage") + Math.max(1, (int) damage)));
    }
}
