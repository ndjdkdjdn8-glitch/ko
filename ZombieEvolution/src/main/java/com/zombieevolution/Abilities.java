package com.zombieevolution;

import com.zombieevolution.entity.EvoZombie;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Abilities {
    public record Ability(String id, int energy, float damage, int cooldown) {}

    /** [branch - 1][slot]; slot N unlocks at branch level N + 1. Values come from the design document. */
    public static final Ability[][] ALL = {
            {a("heavy_smash", 6, 20, 40), a("ground_breaker", 8, 45, 120), a("crushing_strike", 10, 60, 160),
                    a("rage_mode", 0, 50, 900), a("brute_roar", 2, 35, 200)},
            {a("dash_strike", 4, 20, 40), a("claw_combo", 6, 35, 80), a("hunter_leap", 7, 45, 120),
                    a("frenzy", 0, 50, 900), a("sonic_roar", 3, 40, 200)},
            {a("infection_projectile", 4, 20, 30), a("infection_cloud", 3, 40, 120), a("corrosion", 5, 50, 160),
                    a("plague_burst", 8, 75, 240), a("toxic_roar", 2, 35, 200)},
            {a("alpha_strike", 8, 35, 60), a("devastation", 12, 75, 240), a("evolution_surge", 0, 70, 900),
                    a("summon_horde", 0, 100, 1200), a("king_of_infection", 15, 150, 600)},
    };

    private static Ability a(String id, int energy, float damage, int cooldown) {
        return new Ability(id, energy, damage, cooldown);
    }

    private static final Map<UUID, Integer> HELD = new HashMap<>();
    private static final Map<UUID, Long> DODGING = new HashMap<>();
    private static final Map<UUID, Thrown> THROWN = new HashMap<>();
    private record Thrown(ServerPlayer owner, int until) {}

    static void action(ServerPlayer p, int action, float strafe, float forward) {
        CompoundTag d = PlayerData.get(p);
        if (action >= Network.SET_ARMY && action < Network.SET_ARMY + 5) {
            setArmy(p, d, action - Network.SET_ARMY);
            Network.sync(p);
            return;
        }
        switch (action) {
            case Network.USE -> use(p, d);
            case Network.CYCLE -> {
                int unlocked = PlayerData.level(p);
                if (unlocked > 0) d.putInt("selected", (d.getInt("selected") + 1) % unlocked);
            }
            case Network.GRAB -> grab(p, d);
            case Network.DODGE -> dodge(p, d, strafe, forward);
            case Network.RECRUIT -> recruit(p, d);
            case Network.COMMAND -> setArmy(p, d, (d.getInt("armyMode") + 1) % 5);
            default -> Combat.action(p, d, action);
        }
        Network.sync(p);
    }

    private static void setArmy(ServerPlayer p, CompoundTag d, int mode) {
        d.putInt("armyMode", mode);
        say(p, "army" + mode);
    }

    /** Short message above the hotbar, so a failed action is never silent. */
    static void say(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("msg.zombieevolution." + key, args), true);
    }

    private static void use(ServerPlayer p, CompoundTag d) {
        int branch = d.getInt("branch");
        if (branch < PlayerData.BRUTE || branch > PlayerData.ALPHA) {
            say(p, "nobranch");
            return;
        }
        int slot = d.getInt("selected");
        if (slot >= PlayerData.level(p)) return;
        Ability ab = ALL[branch - 1][slot];
        long now = p.level().getGameTime();
        String cd = "cd_" + ab.id();
        if (d.getLong(cd) > now) {
            say(p, "cooldown", (d.getLong(cd) - now) / 20 + 1);
            return;
        }
        if (d.getInt("energy") < ab.energy()) {
            say(p, "noenergy");
            return;
        }
        d.putInt("energy", d.getInt("energy") - ab.energy());
        d.putLong(cd, now + ab.cooldown());
        Combat.input(p, 'K');

        ServerLevel level = p.serverLevel();
        float dmg = ab.damage();
        Vec3 look = p.getLookAngle();
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);

        switch (ab.id()) {
            case "heavy_smash", "alpha_strike", "crushing_strike" -> cone(p, 4, dmg, 1.2, ParticleTypes.CRIT);
            case "ground_breaker", "devastation" -> area(p, p.position(), 6, dmg, 0.9, ParticleTypes.EXPLOSION);
            case "brute_roar", "sonic_roar", "toxic_roar" -> {
                area(p, p.position(), 8, dmg, 1.5, ParticleTypes.SONIC_BOOM);
                for (LivingEntity t : targets(p, p.position(), 8)) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                }
            }
            case "dash_strike" -> { lunge(p, look.x * 2.0, 0.2, look.z * 2.0); cone(p, 5, dmg, 0.6, ParticleTypes.SWEEP_ATTACK); }
            case "claw_combo" -> cone(p, 3.5, dmg, 0.2, ParticleTypes.SWEEP_ATTACK);
            case "hunter_leap" -> {
                lunge(p, look.x * 1.4, 0.8, look.z * 1.4);
                area(p, p.position().add(look.scale(5)), 3, dmg, 0.5, ParticleTypes.CLOUD);
            }
            case "rage_mode", "frenzy", "evolution_surge" -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 2));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, ab.id().equals("frenzy") ? 2 : 1));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 300, 2));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0));
                d.putLong("rageEnd", now + 300);
            }
            case "infection_projectile", "corrosion" -> beam(p, 24, dmg);
            case "infection_cloud" -> area(p, p.position().add(look.scale(6)), 4, dmg, 0.1, ParticleTypes.SNEEZE);
            case "plague_burst" -> area(p, p.position(), 7, dmg, 1.0, ParticleTypes.SNEEZE);
            case "summon_horde" -> summon(p, level);
            case "king_of_infection" -> area(p, p.position(), 12, dmg, 1.4, ParticleTypes.DRAGON_BREATH);
            default -> {}
        }
        switch (ab.id()) {
            case "ground_breaker", "devastation", "king_of_infection" -> {
                Fx.ring(level, p, 4, ParticleTypes.CAMPFIRE_COSY_SMOKE);
                Fx.ring(level, p, 7, ParticleTypes.EXPLOSION);
                Network.animate(p, Network.ANIM_HEAVY);
            }
            case "rage_mode", "frenzy", "evolution_surge" -> {
                Fx.burst(level, p, ParticleTypes.ANGRY_VILLAGER, 12);
                Fx.ring(level, p, 2, ParticleTypes.FLAME);
            }
            case "claw_combo" -> Network.animate(p, Network.ANIM_SWEEP);
            case "plague_burst", "infection_cloud" -> Fx.ring(level, p, 5, ParticleTypes.SNEEZE);
            case "summon_horde" -> Fx.ring(level, p, 3, ParticleTypes.WITCH);
            default -> {}
        }
        level.playSound(null, p.blockPosition(), ab.id().endsWith("roar") ? ZombieEvolution.ROAR_SOUND.get()
                : SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1f);
    }

    private static boolean isAlly(ServerPlayer p, LivingEntity e) {
        return e == p || (e instanceof EvoZombie z && p.getUUID().equals(z.owner()));
    }

    static List<LivingEntity> targets(ServerPlayer p, Vec3 c, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(c, c).inflate(r),
                e -> e.isAlive() && !isAlly(p, e)
                        && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                        && !(e instanceof net.minecraft.world.entity.player.Player other && !p.canHarmPlayer(other))
                        && !(e instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(p)));
    }

    private static void hit(ServerPlayer p, LivingEntity t, float dmg, double knock) {
        t.hurt(p.damageSources().playerAttack(p), dmg);
        Vec3 away = t.position().subtract(p.position());
        t.knockback(knock, -away.x, -away.z);
    }

    private static void area(ServerPlayer p, Vec3 c, double r, float dmg, double knock, ParticleOptions fx) {
        for (LivingEntity t : targets(p, c, r)) hit(p, t, dmg, knock);
        p.serverLevel().sendParticles(fx, c.x, c.y + 1, c.z, 20, r / 2, 0.5, r / 2, 0.02);
    }

    private static void cone(ServerPlayer p, double r, float dmg, double knock, ParticleOptions fx) {
        Vec3 look = p.getLookAngle();
        for (LivingEntity t : targets(p, p.position(), r)) {
            Vec3 to = t.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            if (to.dot(look) > 0.4 && p.hasLineOfSight(t)) hit(p, t, dmg, knock);
        }
        Vec3 at = p.getEyePosition().add(look.scale(2));
        p.serverLevel().sendParticles(fx, at.x, at.y, at.z, 8, 0.5, 0.4, 0.5, 0.05);
    }

    private static void beam(ServerPlayer p, int range, float dmg) {
        Vec3 pos = p.getEyePosition();
        Vec3 step = p.getLookAngle().scale(0.5);
        for (int i = 0; i < range * 2; i++) {
            pos = pos.add(step);
            p.serverLevel().sendParticles(ParticleTypes.SNEEZE, pos.x, pos.y, pos.z, 2, 0.05, 0.05, 0.05, 0);
            if (!p.level().getBlockState(net.minecraft.core.BlockPos.containing(pos)).getCollisionShape(p.level(),
                    net.minecraft.core.BlockPos.containing(pos)).isEmpty()) return;
            List<LivingEntity> found = targets(p, pos, 0.4);
            if (!found.isEmpty()) {
                hit(p, found.get(0), dmg, 0.4);
                found.get(0).addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                return;
            }
        }
    }

    private static void lunge(ServerPlayer p, double x, double y, double z) {
        p.setDeltaMovement(x, y, z);
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    public static int armyLimit(int level) { return 2 + level * 2; }

    private static int followers(ServerPlayer p) {
        return p.level().getEntitiesOfClass(EvoZombie.class, p.getBoundingBox().inflate(64),
                z -> z.isAlive() && p.getUUID().equals(z.owner())).size();
    }

    private static void summon(ServerPlayer p, ServerLevel level) {
        int room = armyLimit(PlayerData.level(p)) - followers(p);
        for (int i = 0; i < Math.min(4, room); i++) {
            EvoZombie z = ZombieEvolution.RUNNER.get().spawn(level,
                    p.blockPosition().offset(p.getRandom().nextInt(5) - 2, 0, p.getRandom().nextInt(5) - 2),
                    MobSpawnType.MOB_SUMMONED);
            if (z != null) z.recruit(p.getUUID());
        }
    }

    private static void recruit(ServerPlayer p, CompoundTag d) {
        if (d.getInt("branch") != PlayerData.ALPHA) {
            p.displayClientMessage(Component.translatable("msg.zombieevolution.alphaonly"), true);
            return;
        }
        int limit = armyLimit(PlayerData.level(p));
        int have = followers(p);
        int before = have;
        for (EvoZombie z : p.level().getEntitiesOfClass(EvoZombie.class, p.getBoundingBox().inflate(6),
                z -> z.owner() == null && !z.isBoss() && !z.isAlien())) {
            if (have++ >= limit) break;
            z.recruit(p.getUUID());
            GameEvents.award(p, "army_commander");
            p.serverLevel().sendParticles(ParticleTypes.WITCH, z.getX(), z.getY() + 2, z.getZ(), 15, 0.3, 0.3, 0.3, 0);
        }
        int joined = Math.min(have, limit) - before;
        say(p, "recruited", Math.max(0, joined), Math.min(have, limit), limit);
    }

    static boolean spend(CompoundTag d, int stamina) {
        if (d.getInt("stamina") < stamina) return false;
        d.putInt("stamina", d.getInt("stamina") - stamina);
        return true;
    }

    private static void dodge(ServerPlayer p, CompoundTag d, float strafe, float forward) {
        if (!p.onGround()) return;
        if (!spend(d, 25)) {
            say(p, "nostamina");
            return;
        }
        // Dodge in the direction of movement, or backwards when standing still.
        double yaw = Math.toRadians(p.getYRot());
        double x = Math.sin(yaw), z = -Math.cos(yaw);
        if (strafe != 0 || forward != 0) {
            x = strafe * Math.cos(yaw) - forward * Math.sin(yaw);
            z = forward * Math.cos(yaw) + strafe * Math.sin(yaw);
        }
        Vec3 dir = new Vec3(x, 0, z).normalize().scale(1.2);
        lunge(p, dir.x, 0.25, dir.z);
        Network.animate(p, Network.ANIM_DODGE);
        Fx.burst(p.serverLevel(), p, ParticleTypes.POOF, 12);
        Combat.input(p, 'D');
        DODGING.put(p.getUUID(), p.level().getGameTime() + 10);
    }

    static boolean isDodging(ServerPlayer p) {
        Long until = DODGING.get(p.getUUID());
        return until != null && until > p.level().getGameTime() && until - p.level().getGameTime() <= 10;
    }

    /** First press grabs the zombie in front, second press spins and throws it. */
    private static void grab(ServerPlayer p, CompoundTag d) {
        Integer id = HELD.remove(p.getUUID());
        if (id != null) {
            if (p.level().getEntity(id) instanceof LivingEntity t && t.isAlive()) {
                Vec3 v = p.getLookAngle().scale(1.8);
                t.setDeltaMovement(v.x, v.y + 0.3, v.z);
                t.hurtMarked = true;
                THROWN.put(t.getUUID(), new Thrown(p, t.tickCount + 20));
                Combat.input(p, 'T');
                p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 12, 1, 0.2, 1, 0);
            }
            return;
        }
        if (d.getInt("stage") < 3) {
            p.displayClientMessage(Component.translatable("msg.zombieevolution.grabstage"), true);
            return;
        }
        targets(p, p.position(), 3).stream()
                .filter(t -> t instanceof net.minecraft.world.entity.monster.Zombie
                        && !(t instanceof EvoZombie z && z.isBoss()) && p.hasLineOfSight(t))
                .findFirst()
                .ifPresent(t -> {
                    if (spend(d, 30)) {
                        HELD.put(p.getUUID(), t.getId());
                        Combat.input(p, 'G');
                    } else {
                        say(p, "nostamina");
                    }
                });
    }

    static void tickHeld(ServerPlayer p) {
        Integer id = HELD.get(p.getUUID());
        if (id == null) return;
        if (!p.isAlive() || !(p.level().getEntity(id) instanceof LivingEntity t) || !t.isAlive()) {
            HELD.remove(p.getUUID());
            return;
        }
        t.teleportTo(p.getX(), p.getY() + p.getBbHeight() + 0.2, p.getZ());
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance = 0;
    }

    static void tickThrown(LivingEntity e) {
        Thrown th = THROWN.get(e.getUUID());
        if (th == null) return;
        List<LivingEntity> hits = targets(th.owner(), e.position(), 1.2);
        hits.remove(e);
        if (!hits.isEmpty() || e.tickCount >= th.until() || !e.isAlive()) {
            THROWN.remove(e.getUUID());
            if (e.isAlive()) hit(th.owner(), e, 8, 0.2);
            for (LivingEntity t : hits) hit(th.owner(), t, 10, 0.8);
        }
    }

    static void forget(UUID player) {
        HELD.remove(player);
        DODGING.remove(player);
    }
}
