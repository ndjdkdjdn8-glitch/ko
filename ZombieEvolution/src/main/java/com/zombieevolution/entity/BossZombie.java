package com.zombieevolution.entity;

import com.zombieevolution.Fx;
import com.zombieevolution.GameEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.AreaEffectCloud;
import com.zombieevolution.PlayerData;
import com.zombieevolution.ZombieEvolution;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

public class BossZombie extends EvoZombie {
    private final ServerBossEvent bar;
    private int phase = 1;
    private int transition, windup, windupDamage;
    private double windupRadius;

    /** Bosses cannot be hurt while changing phase. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (transition > 0 && source.getEntity() != null) return false;
        return super.hurt(source, amount);
    }

    /** A slam that is announced first, so the player has time to dodge. */
    private void telegraph(double radius, int damage) {
        windup = 20;
        windupRadius = radius;
        windupDamage = damage;
        animate(ANIM_ROAR);
        Fx.sound(this, ZombieEvolution.GROWL_SOUND.get(), 2f, 0.6f);
    }

    private void tickScripted() {
        if (!(level() instanceof ServerLevel sl)) return;
        if (windup > 0) {
            if (windup % 5 == 0) Fx.ring(sl, this, windupRadius, ParticleTypes.FLAME);
            if (--windup == 0) {
                smash(windupRadius, windupDamage);
                Fx.ring(sl, this, windupRadius, ParticleTypes.EXPLOSION);
            }
        }
        if (transition > 0) {
            getNavigation().stop();
            Fx.burst(sl, this, ParticleTypes.SOUL_FIRE_FLAME, 6);
            if (--transition == 0) {
                Fx.ring(sl, this, 6, ParticleTypes.SONIC_BOOM);
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6),
                        e -> e != this && !(e instanceof Zombie) && canAttack(e))) {
                    e.knockback(2.0, getX() - e.getX(), getZ() - e.getZ());
                    e.hurtMarked = true;
                }
            }
        }
    }

    /** The extra move each boss gains after its first phase. */
    private void special2(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        EntityType<?> type = getType();
        if (type == ZombieEvolution.BUTCHER.get()) {
            leapAt(t, 1.8);
            telegraph(6, 12 + phase * 2);
        } else if (type == ZombieEvolution.PLAGUE_MOTHER.get()) {
            AreaEffectCloud cloud = new AreaEffectCloud(sl, t.getX(), t.getY(), t.getZ());
            cloud.setOwner(this);
            cloud.setRadius(3.5f);
            cloud.setDuration(120);
            cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 80, phase - 2));
            sl.addFreshEntity(cloud);
        } else if (type == ZombieEvolution.RAVAGER.get()) {
            addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0));
            randomTeleport(t.getX() - t.getLookAngle().x * 3, t.getY(), t.getZ() - t.getLookAngle().z * 3, true);
        } else if (type == ZombieEvolution.ALIEN_BOSS.get()) {
            for (int i = 0; i < 3; i++) spit(t, 6);
        } else if (type == ZombieEvolution.ALPHA_KING.get()) {
            rally(t);
            telegraph(12, 16 + phase * 2);
        }
    }

    public BossZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        bar = new ServerBossEvent(getType().getDescription(), BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.NOTCHED_6);
        setPersistenceRequired();
        xpReward = 100;
    }

    @Override public boolean isBoss() { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        float hp = getHealth() / getMaxHealth();
        bar.setProgress(hp);
        int now = hp > 0.66f ? 1 : hp > 0.33f ? 2 : 3;
        if (now > phase) {
            phase = now;
            transition = 40;
            windup = 0;
            animate(ANIM_ROAR);
            playSound(ZombieEvolution.PHASE_SOUND.get(), 3f, 0.8f);
            if (phase == 3 && ZombieEvolution.BOSS_MUSIC.get()) playSound(ZombieEvolution.MUSIC_SOUND.get(), 3f, 1f);
            addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, Integer.MAX_VALUE, phase - 2));
            if (phase == 3) addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, Integer.MAX_VALUE, 0));
        }
        bar.setName(getType().getDescription().copy().append(" [" + phase + "/3]"));
        LivingEntity t = getTarget();
        tickScripted();
        if (t == null || transition > 0 || windup > 0) return;
        if (phase > 1 && tickCount % 160 == 0 && canAttack(t)) special2(t);
        else if (tickCount % (120 - phase * 25) == 0) attack(t);
    }

    private void attack(LivingEntity t) {
        EntityType<?> type = getType();
        double dist = distanceTo(t);
        if (type == ZombieEvolution.BUTCHER.get()) {
            if (dist > 5) leapAt(t, 1.4);
            else telegraph(5, 8 + phase * 2);
        } else if (type == ZombieEvolution.PLAGUE_MOTHER.get()) {
            if (phase > 1 && random.nextBoolean()) minions(ZombieEvolution.SPITTER.get(), t);
            else if (dist < 20 && hasLineOfSight(t)) spit(t, 5 + phase * 2);
        } else if (type == ZombieEvolution.RAVAGER.get()) {
            if (dist > 3) leapAt(t, 1.6);
            else smash(3.5, 7 + phase * 2);
        } else if (type == ZombieEvolution.ALIEN_BOSS.get()) {
            if (dist < 5) smash(5, 10 + phase * 2);
            else if (phase > 1 && random.nextBoolean()) minions(ZombieEvolution.ALIEN_CREATURE.get(), t);
            else if (hasLineOfSight(t)) bolt(t, 8 + phase * 3);
        } else if (type == ZombieEvolution.ALPHA_KING.get()) {
            switch (random.nextInt(phase + 1)) {
                case 0 -> smash(6, 10 + phase * 3);
                case 1 -> leapAt(t, 1.6);
                case 2 -> { minions(ZombieEvolution.RUNNER.get(), t); rally(t); }
                default -> smash(10, 20);
            }
        }
    }

    private void minions(EntityType<EvoZombie> type, LivingEntity t) {
        if (!(level() instanceof ServerLevel sl) || owner() != null) return;
        // Cap the helpers so long fights do not flood the server.
        if (level().getEntitiesOfClass(EvoZombie.class, getBoundingBox().inflate(24), z -> !z.isBoss()).size() >= 8) return;
        for (int i = 0; i < 2; i++) {
            EvoZombie z = type.spawn(sl, blockPosition().offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2),
                    MobSpawnType.MOB_SUMMONED);
            if (z != null) z.setTarget(t);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            spawnAtLocation(new net.minecraft.world.item.ItemStack(ZombieEvolution.ALPHA_ESSENCE.get(),
                    getType() == ZombieEvolution.ALPHA_KING.get() ? 5 : 2));
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (owner() != null) return;
        bar.addPlayer(p);
        // Boss entrance: a short title that fades by itself.
        p.connection.send(new ClientboundSetTitleTextPacket(getType().getDescription()));
    }

    /** A boss below 15% health can be recruited by a level 4+ Alpha holding Alpha Essence. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (owner() != null || !stack.is(ZombieEvolution.ALPHA_ESSENCE.get())
                || getType() == ZombieEvolution.ALPHA_KING.get() || getHealth() > getMaxHealth() * 0.15f) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer sp && PlayerData.branch(sp) == PlayerData.ALPHA && PlayerData.level(sp) >= 4) {
            recruit(sp.getUUID());
            bar.removeAllPlayers();
            setHealth(getMaxHealth() * 0.5f);
            if (!sp.getAbilities().instabuild) stack.shrink(1);
            GameEvents.award(sp, "army_commander");
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ZePhase", phase);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = Math.max(1, tag.getInt("ZePhase"));
    }
}
