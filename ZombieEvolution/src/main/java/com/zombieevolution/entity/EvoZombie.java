package com.zombieevolution.entity;

import com.zombieevolution.Fx;
import com.zombieevolution.PlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import com.zombieevolution.ZombieEvolution;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

public class EvoZombie extends Zombie {
    @Nullable private UUID owner;

    public EvoZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier attributes(double health, double damage, double speed, double knockbackResist) {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResist)
                .add(Attributes.FOLLOW_RANGE, 40)
                .build();
    }

    @Nullable public UUID owner() { return owner; }
    public boolean isBoss() { return false; }
    public boolean isAlien() {
        return ForgeRegistries.ENTITY_TYPES.getKey(getType()).getPath().startsWith("alien");
    }
    private int rank;

    // Client animation state, set by entity events.
    public static final byte ANIM_SLAM = 70, ANIM_LEAP = 71, ANIM_SPIT = 72, ANIM_BLOCK = 73, ANIM_ROAR = 74;
    public byte pose;
    public int poseStart;
    private int defendReady;
    private UUID studied;
    private int hitsTaken;

    protected void animate(byte anim) { level().broadcastEntityEvent(this, anim); }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= ANIM_SLAM && id <= ANIM_ROAR) {
            pose = id;
            poseStart = tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Share of the player's actions that used this key (0..1). */
    private static float habit(Player p, char key) {
        CompoundTag d = PlayerData.get(p);
        int total = d.getInt("style_total");
        return total < 8 ? 0 : d.getInt("style_" + key) / (float) total;
    }

    private String typeName() { return ForgeRegistries.ENTITY_TYPES.getKey(getType()).getPath(); }

    /**
     * Monsters defend themselves, and get better at it the longer they fight the same player:
     * agile ones dodge, tough ones block. Very heavy hits break a block.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && owner == null && source.getEntity() instanceof ServerPlayer p
                && source.getDirectEntity() == p) {
            if (!p.getUUID().equals(studied)) {
                studied = p.getUUID();
                hitsTaken = 0;
            }
            hitsTaken = Math.min(12, hitsTaken + 1);
            if (tickCount >= defendReady) {
                float learned = hitsTaken * 0.02f + habit(p, 'Q') * 0.2f;
                String n = typeName();
                boolean agile = n.equals("runner") || n.equals("ravager") || n.equals("alien_hunter") || n.equals("alien_creature");
                boolean tough = n.equals("brute") || n.equals("alpha") || n.equals("butcher")
                        || n.equals("alpha_king") || n.equals("alien_elite");
                if (agile && random.nextFloat() < 0.1f + learned) {
                    defendReady = tickCount + 40;
                    Vec3 away = position().subtract(p.position()).normalize();
                    double side = random.nextBoolean() ? 0.8 : -0.8;
                    setDeltaMovement(-away.z * side, 0.25, away.x * side);
                    animate(ANIM_LEAP);
                    return false;
                }
                if (tough && amount <= 14 && random.nextFloat() < 0.1f + learned) {
                    defendReady = tickCount + 30;
                    animate(ANIM_BLOCK);
                    Fx.sound(this, ZombieEvolution.BLOCK_SOUND.get(), 1f, 1f);
                    return super.hurt(source, amount * 0.3f);
                }
            }
        }
        return super.hurt(source, amount);
    }

    /** Answers the player's favourite habit. */
    private void adapt(Player p) {
        if (tickCount % 70 != 0) return;
        double dist = distanceTo(p);
        if (habit(p, 'B') > 0.25f && dist < 4) {
            // Turtling player: break the guard by throwing them upwards.
            animate(ANIM_SLAM);
            if (p.hurt(damageSources().mobAttack(this), 3)) {
                p.push(0, 0.6, 0);
                p.hurtMarked = true;
            }
        } else if (habit(p, 'D') > 0.25f && dist < 14 && hasLineOfSight(p)) {
            spit(p, 3);
        } else if (habit(p, 'K') > 0.25f && dist > 3 && dist < 12 && onGround()) {
            leapAt(p, 1.0);
        }
    }

    @Override
    protected boolean shouldDespawnInPeaceful() { return owner == null; }

    @Override
    protected SoundEvent getAmbientSound() {
        return isAlien() ? ZombieEvolution.ALIEN_SOUND.get() : ZombieEvolution.GROWL_SOUND.get();
    }

    /** Alpha Essence upgrades your own follower, up to three ranks. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(ZombieEvolution.ALPHA_ESSENCE.get()) || !player.getUUID().equals(owner) || rank >= 3) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide) {
            rank++;
            boost(Attributes.MAX_HEALTH, 1.3);
            boost(Attributes.ATTACK_DAMAGE, 1.25);
            boost(Attributes.ARMOR, 1.0);
            setHealth(getMaxHealth());
            setCustomName(getType().getDescription().copy().append(" " + "★".repeat(rank)));
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void boost(Attribute attribute, double factor) {
        AttributeInstance inst = getAttribute(attribute);
        if (inst != null) inst.setBaseValue(inst.getBaseValue() * factor + (attribute == Attributes.ARMOR ? 3 : 0));
    }

    public void recruit(UUID id) {
        owner = id;
        setTarget(null);
        setPersistenceRequired();
    }

    /** No baby variants, so no chicken jockeys either. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        return super.finalizeSpawn(level, difficulty, reason, new Zombie.ZombieGroupData(false, false), tag);
    }

    @Override public void setBaby(boolean baby) {}
    @Override protected boolean isSunSensitive() { return false; }
    @Override protected boolean convertsInWater() { return false; }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (owner != null) {
            if (target.getUUID().equals(owner)) return false;
            if (target instanceof EvoZombie z && owner.equals(z.owner)) return false;
            if (target instanceof Player) return false;
            // Followers must not inherit the vanilla zombie habit of hunting villagers.
            if (target instanceof AbstractVillager) return false;
            if (target instanceof TamableAnimal pet && owner.equals(pet.getOwnerUUID())) return false;
        }
        return super.canAttack(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && !canAttack(target)) {
            setTarget(null);
            target = null;
        }
        if (owner != null) followOwner();
        // Followers keep their special moves.
        if (getTarget() != null && !isBoss()) {
            special(getTarget());
            if (owner == null && getTarget() instanceof Player prey) adapt(prey);
        }
    }

    private void followOwner() {
        Player p = level().getPlayerByUUID(owner);
        if (p == null) return;
        int mode = PlayerData.get(p).getInt("armyMode"); // follow, stay, attack, defend, return
        if (mode == 1) {
            getNavigation().stop();
            setTarget(null);
            return;
        }
        if (mode == 4) {
            setTarget(null);
            if (distanceToSqr(p) > 256) teleportTo(p.getX(), p.getY(), p.getZ());
            else if (tickCount % 10 == 0) getNavigation().moveTo(p, 1.3);
            return;
        }
        LivingEntity enemy = p.getLastHurtMob() != null ? p.getLastHurtMob() : p.getLastHurtByMob();
        if (mode >= 2 && (enemy == null || !enemy.isAlive()) && getTarget() == null && tickCount % 20 == 0) {
            // Attack hunts around the follower, defend only guards the owner.
            LivingEntity center = mode == 2 ? this : p;
            enemy = level().getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(mode == 2 ? 24 : 8),
                    e -> e instanceof Enemy && e.isAlive() && canAttack(e)).stream().findFirst().orElse(null);
        }
        if (mode == 0 && getTarget() == null && distanceToSqr(p) > 576) {
            teleportTo(p.getX(), p.getY(), p.getZ());
            return;
        }
        if (enemy != null && enemy.isAlive() && canAttack(enemy)) {
            setTarget(enemy);
        } else if (getTarget() == null && tickCount % 10 == 0 && distanceToSqr(p) > 25) {
            getNavigation().moveTo(p, 1.2);
        }
    }

    /** Each type fights differently. */
    private void special(LivingEntity t) {
        double dist = distanceTo(t);
        EntityType<?> type = getType();
        if (type == ZombieEvolution.RUNNER.get() && tickCount % 50 == 0 && dist > 3 && dist < 9 && onGround()) {
            leapAt(t, 0.9);
        } else if (type == ZombieEvolution.SPITTER.get() && tickCount % 60 == 0 && dist < 16 && hasLineOfSight(t)) {
            spit(t, 4);
        } else if (type == ZombieEvolution.BRUTE.get() && tickCount % 80 == 0 && dist < 4) {
            smash(3.5, 6);
        } else if (type == ZombieEvolution.ALPHA.get() && owner == null && tickCount % 200 == 0) {
            rally(t);
        } else if (type == ZombieEvolution.ALIEN_CREATURE.get() && tickCount % 40 == 0 && dist < 7 && onGround()) {
            leapAt(t, 0.8);
        } else if (type == ZombieEvolution.ALIEN_HUNTER.get() && tickCount % 100 == 0 && dist > 5 && dist < 20) {
            randomTeleport(t.getX() + random.nextInt(5) - 2, t.getY(), t.getZ() + random.nextInt(5) - 2, true);
        } else if (type == ZombieEvolution.ALIEN_BRUTE.get() && tickCount % 80 == 0 && dist < 4) {
            smash(4, 8);
        } else if (type == ZombieEvolution.ALIEN_ELITE.get() && tickCount % 50 == 0 && dist < 20 && hasLineOfSight(t)) {
            bolt(t, 7);
        }
    }

    protected void leapAt(LivingEntity t, double power) {
        Vec3 d = t.position().subtract(position()).normalize().scale(power);
        setDeltaMovement(d.x, 0.45, d.z);
        animate(ANIM_LEAP);
    }

    protected void spit(LivingEntity t, float damage) {
        if (level().isClientSide) return;
        AcidGlob glob = new AcidGlob(this, level(), damage);
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        double dy = t.getY(0.5) - glob.getY() + Math.sqrt(dx * dx + dz * dz) * 0.1;
        glob.shoot(dx, dy, dz, 1.3f, 3f);
        level().addFreshEntity(glob);
        animate(ANIM_SPIT);
        Fx.sound(this, ZombieEvolution.ACID_SOUND.get(), 1f, 0.8f);
    }

    protected void bolt(LivingEntity t, float damage) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 from = getEyePosition();
        Vec3 delta = t.getEyePosition().subtract(from);
        for (int i = 1; i <= 20; i++) {
            Vec3 at = from.add(delta.scale(i / 20.0));
            sl.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        t.hurt(damageSources().mobAttack(this), damage);
    }

    protected void smash(double radius, float damage) {
        if (!(level() instanceof ServerLevel sl)) return;
        animate(ANIM_SLAM);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                e -> e != this && !(e instanceof Zombie) && e.isAlive() && canAttack(e)
                        && (owner == null || e instanceof Enemy || e == getTarget()))) {
            if (e.hurt(damageSources().mobAttack(this), damage)) {
                e.knockback(1.2, getX() - e.getX(), getZ() - e.getZ());
            }
        }
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 6, radius / 2, 0.1, radius / 2, 0);
    }

    protected void rally(LivingEntity t) {
        animate(ANIM_ROAR);
        Fx.sound(this, ZombieEvolution.ROAR_SOUND.get(), 1.5f, 1f);
        for (Zombie z : level().getEntitiesOfClass(Zombie.class, getBoundingBox().inflate(16),
                z -> z != this && !(z instanceof EvoZombie e && e.owner != null))) {
            z.setTarget(t);
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("ZeOwner", owner);
        tag.putInt("ZeRank", rank);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("ZeOwner")) owner = tag.getUUID("ZeOwner");
        rank = tag.getInt("ZeRank");
    }
}
