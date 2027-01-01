package com.zombieevolution;

import com.zombieevolution.entity.AcidGlob;
import com.zombieevolution.entity.BossZombie;
import com.zombieevolution.entity.EvoZombie;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

public final class GameEvents {
    private static final UUID HEALTH = UUID.fromString("5a1d7b10-0d4e-4c19-9d55-6c3f3b1a0001");
    private static final UUID DAMAGE = UUID.fromString("5a1d7b10-0d4e-4c19-9d55-6c3f3b1a0002");
    private static final UUID SPEED = UUID.fromString("5a1d7b10-0d4e-4c19-9d55-6c3f3b1a0003");

    public static void applyStats(ServerPlayer p) {
        int stage = PlayerData.stage(p), branch = PlayerData.branch(p), lvl = PlayerData.level(p);
        set(p, Attributes.MAX_HEALTH, HEALTH,
                stage * 2 + PlayerData.get(p).getInt("absorbed") * 4 + (branch == PlayerData.BRUTE ? lvl * 4 : branch == PlayerData.ALPHA ? lvl * 3 : lvl));
        set(p, Attributes.ATTACK_DAMAGE, DAMAGE,
                stage + (branch == PlayerData.BRUTE ? lvl * 2 : branch == PlayerData.ALPHA ? lvl * 1.5 : lvl * 0.5));
        set(p, Attributes.MOVEMENT_SPEED, SPEED,
                stage * 0.003 + (branch == PlayerData.RUNNER ? lvl * 0.01 : 0));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void set(ServerPlayer p, Attribute attr, UUID id, double value) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        if (value != 0) {
            inst.addTransientModifier(new AttributeModifier(id, "zombieevolution", value, AttributeModifier.Operation.ADDITION));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        Abilities.tickHeld(p);
        CompoundTag d = PlayerData.get(p);
        if (p.tickCount % 20 != 0) return;
        int stage = d.getInt("stage");
        d.putInt("stamina", Math.min(PlayerData.MAX_STAMINA, d.getInt("stamina") + 10));
        d.putInt("energy", Math.min(PlayerData.MAX_ENERGY, d.getInt("energy") + (stage > 0 ? 4 : 0)));
        if (stage > 0 && stage < 5) {
            d.putDouble("infection", d.getDouble("infection") + ZombieEvolution.INFECTION_SPEED.get());
            if (d.getDouble("infection") >= ZombieEvolution.STAGE_POINTS.get()) {
                d.putDouble("infection", 0);
                d.putInt("stage", stage + 1);
                p.displayClientMessage(Component.translatable("msg.zombieevolution.stage", stage + 1), false);
                Fx.burst(p.serverLevel(), p, ParticleTypes.WITCH, 40);
                Fx.sound(p, ZombieEvolution.TRANSFORM_SOUND.get(), 1f, 1f);
                Network.animate(p, Network.ANIM_TRANSFORM);
                applyStats(p);
            }
        }
        stagePassives(p, d.getInt("stage"));
        if (p.tickCount % 1200 == 0) zoneBoss(p);
        progressAwards(p);
        Network.sync(p);
    }

    /** Stage 2+ groans, stage 3+ sees in the dark. Called once a second. */
    private static void stagePassives(ServerPlayer p, int stage) {
        if (stage >= 3) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false));
        if (stage >= 2 && p.getRandom().nextInt(30) == 0) {
            Fx.sound(p, ZombieEvolution.GROWL_SOUND.get(), 0.6f, 1.3f - stage * 0.1f);
        }
    }

    /** Stage 4+ is immune to poison. */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && PlayerData.stage(p) >= 4
                && e.getEffectInstance().getEffect() == MobEffects.POISON) {
            e.setResult(Event.Result.DENY);
        }
    }

    /** A full zombie is left alone by ordinary zombies until it attacks them. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Zombie z && !(z instanceof EvoZombie)
                && e.getNewTarget() instanceof ServerPlayer p && PlayerData.stage(p) >= 5
                && z.getLastHurtByMob() != p) {
            e.setCanceled(true);
        }
    }

    /** From stage 3 rotten flesh is proper food. */
    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().is(Items.ROTTEN_FLESH) && PlayerData.stage(p) >= 3) {
            p.removeEffect(MobEffects.HUNGER);
            p.getFoodData().eat(3, 0.6f);
            p.heal(2);
        }
    }

    /** Each region of the infected world has its own boss. */
    private static void zoneBoss(ServerPlayer p) {
        if (p.level().dimension() != RiftItem.WASTELAND || !ZombieEvolution.ZONE_BOSSES.get()
                || p.isCreative() || p.isSpectator() || p.getRandom().nextInt(4) != 0) return;
        ServerLevel level = p.serverLevel();
        String biome = level.getBiome(p.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("");
        EntityType<BossZombie> type = switch (biome) {
            case "ruined_city" -> ZombieEvolution.BUTCHER.get();
            case "plague_swamp" -> ZombieEvolution.PLAGUE_MOTHER.get();
            case "infection_forest" -> ZombieEvolution.RAVAGER.get();
            case "alien_territory" -> ZombieEvolution.ALIEN_BOSS.get();
            case "mutated_caves" -> ZombieEvolution.ALPHA_KING.get();
            default -> null;
        };
        if (type == null || !level.getEntitiesOfClass(BossZombie.class, p.getBoundingBox().inflate(128)).isEmpty()) return;
        double angle = p.getRandom().nextDouble() * Math.PI * 2;
        int x = (int) (p.getX() + Math.cos(angle) * 24), z = (int) (p.getZ() + Math.sin(angle) * 24);
        if (!level.hasChunk(x >> 4, z >> 4)) return;
        int y = biome.equals("mutated_caves") ? p.getBlockY()
                : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isSolid()) return;
        type.spawn(level, pos, MobSpawnType.EVENT);
    }

    /** Loaded followers travel between dimensions with their owner. */
    private static void bringArmy(ServerPlayer p, ResourceKey<Level> from) {
        ServerLevel old = p.server.getLevel(from);
        if (old == null) return;
        List<EvoZombie> army = new ArrayList<>();
        for (Entity e : old.getAllEntities()) {
            if (e instanceof EvoZombie z && z.isAlive() && p.getUUID().equals(z.owner())
                    && PlayerData.get(p).getInt("armyMode") != 1) army.add(z);
        }
        for (EvoZombie z : army) {
            z.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), Set.of(), z.getYRot(), z.getXRot());
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent e) {
        if (!e.getEntity().level().isClientSide) Abilities.tickThrown(e.getEntity());
    }

    /** A dodge avoids attacks for half a second (not void or /kill). */
    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() != null && Abilities.isDodging(p)) {
            e.setCanceled(true);
        }
    }

    /** The player behind a kill or hit: the player, or the owner of the follower that did it. */
    private static ServerPlayer credit(Entity source) {
        if (source instanceof ServerPlayer p) return p;
        if (source instanceof EvoZombie z && z.owner() != null && z.getServer() != null) {
            return z.getServer().getPlayerList().getPlayer(z.owner());
        }
        return null;
    }

    private static boolean isFollowerOf(Entity e, ServerPlayer p) {
        return e instanceof EvoZombie z && p.getUUID().equals(z.owner());
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof EvoZombie z) {
            double mult = z.isBoss() ? ZombieEvolution.BOSS_DAMAGE.get() : ZombieEvolution.MOB_DAMAGE.get();
            e.setAmount((float) (e.getAmount() * mult));
        }
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && e.getEntity() instanceof Enemy
                && !isFollowerOf(e.getEntity(), attacker)) {
            if (e.getSource().getDirectEntity() == attacker) e.setAmount(Combat.counter(attacker, e.getAmount()));
            Combat.addRage(attacker, e.getAmount());
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Entity direct = e.getSource().getDirectEntity();
        if (direct instanceof AcidGlob glob) direct = glob.getOwner();
        if (direct instanceof LivingEntity source) {
            e.setAmount(Combat.defend(p, source, e.getAmount()));
            Combat.addRage(p, e.getAmount());
        }
        if (e.getAmount() <= 0 || !(direct instanceof Zombie bite)
                || (bite instanceof EvoZombie alien && alien.isAlien())) return;
        CompoundTag d = PlayerData.get(p);
        if (d.getInt("stage") == 0 && p.getRandom().nextDouble() < ZombieEvolution.BITE_CHANCE.get()) {
            d.putInt("stage", 1);
            award(p, "first_infection");
            d.putDouble("infection", 0);
            p.displayClientMessage(Component.translatable("msg.zombieevolution.bitten"), false);
            applyStats(p);
            Network.sync(p);
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        ServerPlayer p = credit(e.getSource().getEntity());
        if (p == null || !(e.getEntity() instanceof Enemy) || isFollowerOf(e.getEntity(), p)) return;
        if (e.getEntity() instanceof BossZombie boss) {
            String name = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType()).getPath();
            p.sendSystemMessage(Component.translatable("story.zombieevolution." + name));
            award(p, "boss_slayer");
            CompoundTag progress = PlayerData.get(p);
            if (!progress.getBoolean("absorbed_" + name)) {
                progress.putBoolean("absorbed_" + name, true);
                progress.putInt("absorbed", progress.getInt("absorbed") + 1);
                p.sendSystemMessage(Component.translatable("msg.zombieevolution.absorb"));
                applyStats(p);
            }
            if (boss.getType() == ZombieEvolution.ALPHA_KING.get()) award(p, "alpha_king_slayer");
        }
        CompoundTag d = PlayerData.get(p);
        if (d.getInt("branch") == PlayerData.NONE) return;
        int before = PlayerData.level(p);
        int gain = Math.max(5, (int) (e.getEntity().getMaxHealth() / 4));
        d.putInt("xp", Math.min(400, d.getInt("xp") + gain));
        if (PlayerData.level(p) > before) {
            p.displayClientMessage(Component.translatable("msg.zombieevolution.levelup", PlayerData.level(p)), false);
            // Level reward: full energy and one Alpha Essence.
            d.putInt("energy", PlayerData.MAX_ENERGY);
            ItemStack reward = new ItemStack(ZombieEvolution.ALPHA_ESSENCE.get());
            if (!p.getInventory().add(reward)) p.drop(reward, false);
            Fx.sound(p, ZombieEvolution.LEVELUP_SOUND.get(), 1f, 1f);
            Fx.burst(p.serverLevel(), p, ParticleTypes.TOTEM_OF_UNDYING, 30);
            applyStats(p);
        }
        Network.sync(p);
    }

    public static void award(ServerPlayer p, String id) {
        Advancement a = p.server.getAdvancements().getAdvancement(new ResourceLocation(ZombieEvolution.ID, id));
        if (a == null) return;
        for (String c : p.getAdvancements().getOrStartProgress(a).getRemainingCriteria()) {
            p.getAdvancements().award(a, c);
        }
    }

    private static void progressAwards(ServerPlayer p) {
        int stage = PlayerData.stage(p);
        if (stage >= 1) award(p, "first_infection");
        if (stage >= 2) award(p, "first_transformation");
        if (stage >= 3) award(p, "half_zombie");
        if (stage >= 5) award(p, "full_zombie");
        int branch = PlayerData.branch(p);
        if (branch > 0) award(p, new String[]{"brute", "runner", "spitter", "alpha"}[branch - 1] + "_evolution");
    }

    /** Applies the boss health setting once, when a boss first appears. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || e.loadedFromDisk() || !(e.getEntity() instanceof BossZombie boss)) return;
        // The flag stops a second multiplication when the boss changes dimension.
        if (boss.getPersistentData().getBoolean("ZeScaled")) return;
        boss.getPersistentData().putBoolean("ZeScaled", true);
        AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.setBaseValue(health.getBaseValue() * ZombieEvolution.BOSS_HEALTH.get());
        boss.setHealth(boss.getMaxHealth());
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) { TestCommands.register(e.getDispatcher()); }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Combat.input(p, p.onGround() ? 'Q' : 'J');
    }

    private static void refresh(Player player) {
        if (player instanceof ServerPlayer p) {
            applyStats(p);
            Network.sync(p);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        refresh(e.getEntity());
        if (e.getEntity() instanceof ServerPlayer p && !PlayerData.get(p).getBoolean("intro")) {
            PlayerData.get(p).putBoolean("intro", true);
            for (int i = 1; i <= 3; i++) p.sendSystemMessage(Component.translatable("story.zombieevolution.intro" + i));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        refresh(e.getEntity());
        e.getEntity().setHealth(e.getEntity().getMaxHealth());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        refresh(e.getEntity());
        if (e.getEntity() instanceof ServerPlayer p) bringArmy(p, e.getFrom());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        Abilities.forget(e.getEntity().getUUID());
        Combat.forget(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof Player other && e.getEntity() instanceof ServerPlayer viewer) {
            Network.syncTo(viewer, other);
        }
    }
}
