package com.zombieevolution.entity;

import com.zombieevolution.Fx;
import com.zombieevolution.ZombieEvolution;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A spit that really flies, so it can be dodged. */
public class AcidGlob extends ThrowableItemProjectile {
    private float damage = 4;

    public AcidGlob(EntityType<? extends AcidGlob> type, Level level) { super(type, level); }

    public AcidGlob(LivingEntity shooter, Level level, float damage) {
        super(ZombieEvolution.ACID_GLOB.get(), shooter, level);
        this.damage = damage;
    }

    @Override protected Item getDefaultItem() { return Items.SLIME_BALL; }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide || !(getOwner() instanceof EvoZombie shooter)
                || !(hit.getEntity() instanceof LivingEntity t) || !shooter.canAttack(t)
                || (t instanceof net.minecraft.world.entity.monster.Zombie && t != shooter.getTarget())) return;
        if (t.hurt(damageSources().mobProjectile(this, shooter), damage)) {
            t.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel sl) {
            Fx.burst(sl, this, ParticleTypes.ITEM_SLIME, 12);
            Fx.sound(this, ZombieEvolution.ACID_SOUND.get(), 0.8f, 1f);
            discard();
        }
    }
}
