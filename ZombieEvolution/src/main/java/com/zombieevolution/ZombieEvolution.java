package com.zombieevolution;

import com.zombieevolution.entity.AcidGlob;
import com.zombieevolution.entity.BossZombie;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import com.zombieevolution.entity.EvoZombie;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

@Mod(ZombieEvolution.ID)
public class ZombieEvolution {
    public static final String ID = "zombieevolution";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final List<RegistryObject<Item>> TAB_ITEMS = new ArrayList<>();

    public static final RegistryObject<EntityType<EvoZombie>> BRUTE = zombie("brute", 0.9f, 2.4f);
    public static final RegistryObject<EntityType<EvoZombie>> RUNNER = zombie("runner", 0.6f, 2.0f);
    public static final RegistryObject<EntityType<EvoZombie>> SPITTER = zombie("spitter", 0.6f, 1.95f);
    public static final RegistryObject<EntityType<EvoZombie>> ALPHA = zombie("alpha", 0.8f, 2.3f);
    public static final RegistryObject<EntityType<BossZombie>> BUTCHER = boss("butcher", 1.4f, 3.6f);
    public static final RegistryObject<EntityType<BossZombie>> PLAGUE_MOTHER = boss("plague_mother", 1.2f, 3.1f);
    public static final RegistryObject<EntityType<BossZombie>> RAVAGER = boss("ravager", 1.0f, 3.0f);
    public static final RegistryObject<EntityType<BossZombie>> ALPHA_KING = boss("alpha_king", 1.6f, 4.2f);

    public static final RegistryObject<EntityType<EvoZombie>> ALIEN_CREATURE = zombie("alien_creature", 0.6f, 1.6f);
    public static final RegistryObject<EntityType<EvoZombie>> ALIEN_HUNTER = zombie("alien_hunter", 0.6f, 2.1f);
    public static final RegistryObject<EntityType<EvoZombie>> ALIEN_BRUTE = zombie("alien_brute", 1.0f, 2.5f);
    public static final RegistryObject<EntityType<EvoZombie>> ALIEN_ELITE = zombie("alien_elite", 0.7f, 2.3f);
    public static final RegistryObject<EntityType<BossZombie>> ALIEN_BOSS = boss("alien_boss", 1.4f, 3.6f);

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final RegistryObject<SoundEvent> ROAR_SOUND = sound("roar");
    public static final RegistryObject<SoundEvent> GROWL_SOUND = sound("growl");
    public static final RegistryObject<SoundEvent> ALIEN_SOUND = sound("alien");
    public static final RegistryObject<SoundEvent> HIT_SOUND = sound("hit");
    public static final RegistryObject<SoundEvent> MUSIC_SOUND = sound("boss_music");
    public static final RegistryObject<SoundEvent> TRANSFORM_SOUND = sound("transform");
    public static final RegistryObject<SoundEvent> COMBO_SOUND = sound("combo");
    public static final RegistryObject<SoundEvent> PARRY_SOUND = sound("parry");
    public static final RegistryObject<SoundEvent> BLOCK_SOUND = sound("block");
    public static final RegistryObject<SoundEvent> PHASE_SOUND = sound("boss_phase");
    public static final RegistryObject<SoundEvent> LEVELUP_SOUND = sound("levelup");
    public static final RegistryObject<SoundEvent> ACID_SOUND = sound("acid");

    public static final RegistryObject<EntityType<AcidGlob>> ACID_GLOB = ENTITIES.register("acid_glob",
            () -> EntityType.Builder.<AcidGlob>of(AcidGlob::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("acid_glob"));

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> RUIN =
            FEATURES.register("ruin", () -> new ZoneFeature(ZoneFeature.Kind.RUIN));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> CRASH =
            FEATURES.register("crash_site", () -> new ZoneFeature(ZoneFeature.Kind.CRASH));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> NEST =
            FEATURES.register("nest", () -> new ZoneFeature(ZoneFeature.Kind.NEST));
    public static final RegistryObject<Item> RIFT_KEY = tabbed(ITEMS.register("rift_key",
            () -> new RiftItem(new Item.Properties().stacksTo(1))));
    public static final RegistryObject<Item> FORTRESS_CORE = tabbed(ITEMS.register("fortress_core",
            () -> new FortressItem(new Item.Properties().stacksTo(1))));

    public static final RegistryObject<Item> INFECTION_NEEDLE = needle("infection_needle", NeedleItem.Kind.INFECT);
    public static final RegistryObject<Item> BRUTE_NEEDLE = needle("brute_needle", NeedleItem.Kind.BRUTE);
    public static final RegistryObject<Item> RUNNER_NEEDLE = needle("runner_needle", NeedleItem.Kind.RUNNER);
    public static final RegistryObject<Item> SPITTER_NEEDLE = needle("spitter_needle", NeedleItem.Kind.SPITTER);
    public static final RegistryObject<Item> ALPHA_NEEDLE = needle("alpha_needle", NeedleItem.Kind.ALPHA);
    public static final RegistryObject<Item> CURE = needle("cure", NeedleItem.Kind.CURE);
    public static final RegistryObject<Item> INFECTION_CORE = item("infection_core");
    public static final RegistryObject<Item> MUTATION_CRYSTAL = item("mutation_crystal");
    public static final RegistryObject<Item> ALPHA_ESSENCE = item("alpha_essence");

    static {
        egg("alien_creature", ALIEN_CREATURE, 0x204040, 0x40ffd0);
        egg("alien_hunter", ALIEN_HUNTER, 0x203050, 0x40e0ff);
        egg("alien_brute", ALIEN_BRUTE, 0x402040, 0xff60d0);
        egg("alien_elite", ALIEN_ELITE, 0x303010, 0xe0ff40);
        egg("alien_boss", ALIEN_BOSS, 0x101030, 0x80ffff);
        egg("brute", BRUTE, 0x5a7a4a, 0xb02020);
        egg("runner", RUNNER, 0x5a7a4a, 0x2060c0);
        egg("spitter", SPITTER, 0x5a7a4a, 0x30c030);
        egg("alpha", ALPHA, 0x5a7a4a, 0x8030c0);
        egg("butcher", BUTCHER, 0x501010, 0xd04040);
        egg("plague_mother", PLAGUE_MOTHER, 0x104010, 0x80ff40);
        egg("ravager", RAVAGER, 0x102050, 0x40a0ff);
        egg("alpha_king", ALPHA_KING, 0x200830, 0xd060ff);
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.zombieevolution"))
            .icon(() -> new ItemStack(INFECTION_NEEDLE.get()))
            .displayItems((params, output) -> TAB_ITEMS.forEach(i -> output.accept(i.get())))
            .build());

    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.DoubleValue INFECTION_SPEED;
    public static final ForgeConfigSpec.DoubleValue BITE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue MOB_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue BOSS_DAMAGE;
    public static final ForgeConfigSpec.IntValue STAGE_POINTS;
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;
    public static final ForgeConfigSpec.DoubleValue SPAWN_DENSITY;
    public static final ForgeConfigSpec.DoubleValue BOSS_HEALTH;
    public static final ForgeConfigSpec.BooleanValue BOSS_MUSIC;
    public static final ForgeConfigSpec.BooleanValue ZONE_BOSSES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        INFECTION_SPEED = b.comment("Infection points gained per second").defineInRange("infectionSpeed", 1.0, 0.0, 100.0);
        BITE_CHANCE = b.comment("Chance that a zombie hit infects a human").defineInRange("biteChance", 0.5, 0.0, 1.0);
        MOB_DAMAGE = b.defineInRange("monsterDamageMultiplier", 1.0, 0.1, 10.0);
        BOSS_DAMAGE = b.defineInRange("bossDamageMultiplier", 1.0, 0.1, 10.0);
        STAGE_POINTS = b.comment("Infection points needed for each stage").defineInRange("pointsPerStage", 120, 10, 100000);
        SHOW_HUD = b.define("showHud", true);
        SPAWN_DENSITY = b.comment("1 = normal natural spawning, 0 = none").defineInRange("spawnDensity", 1.0, 0.0, 1.0);
        BOSS_HEALTH = b.defineInRange("bossHealthMultiplier", 1.0, 0.1, 5.0);
        BOSS_MUSIC = b.define("bossMusic", true);
        ZONE_BOSSES = b.comment("Bosses appear in their own regions of the infected world").define("zoneBosses", true);
        CONFIG = b.build();
    }

    public ZombieEvolution() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        SOUNDS.register(bus);
        FEATURES.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::spawns);
        bus.addListener(this::alienAttributes);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
        Network.register();
        MinecraftForge.EVENT_BUS.register(GameEvents.class);
    }

    private static RegistryObject<EntityType<EvoZombie>> zombie(String name, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<EvoZombie>of(EvoZombie::new, MobCategory.MONSTER)
                .sized(w, h).clientTrackingRange(8).build(name));
    }

    private static RegistryObject<EntityType<BossZombie>> boss(String name, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<BossZombie>of(BossZombie::new, MobCategory.MONSTER)
                .sized(w, h).clientTrackingRange(10).fireImmune().build(name));
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    private static RegistryObject<Item> tabbed(RegistryObject<Item> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    private static RegistryObject<Item> item(String name) {
        return tabbed(ITEMS.register(name, () -> new Item(new Item.Properties())));
    }

    private static RegistryObject<Item> needle(String name, NeedleItem.Kind kind) {
        return tabbed(ITEMS.register(name, () -> new NeedleItem(kind, new Item.Properties().stacksTo(16))));
    }

    private static void egg(String name, RegistryObject<? extends EntityType<? extends net.minecraft.world.entity.Mob>> type, int a, int b) {
        tabbed(ITEMS.register(name + "_spawn_egg", () -> new ForgeSpawnEggItem(type, a, b, new Item.Properties())));
    }

    private void attributes(EntityAttributeCreationEvent e) {
        e.put(BRUTE.get(), EvoZombie.attributes(40, 8, 0.21, 0.6));
        e.put(RUNNER.get(), EvoZombie.attributes(18, 4, 0.36, 0.0));
        e.put(SPITTER.get(), EvoZombie.attributes(22, 3, 0.23, 0.0));
        e.put(ALPHA.get(), EvoZombie.attributes(60, 9, 0.27, 0.4));
        e.put(BUTCHER.get(), EvoZombie.attributes(300, 14, 0.24, 0.9));
        e.put(PLAGUE_MOTHER.get(), EvoZombie.attributes(260, 9, 0.23, 0.8));
        e.put(RAVAGER.get(), EvoZombie.attributes(240, 11, 0.34, 0.6));
        e.put(ALPHA_KING.get(), EvoZombie.attributes(600, 18, 0.28, 1.0));
    }

    private void alienAttributes(EntityAttributeCreationEvent e) {
        e.put(ALIEN_CREATURE.get(), EvoZombie.attributes(16, 4, 0.32, 0.0));
        e.put(ALIEN_HUNTER.get(), EvoZombie.attributes(30, 7, 0.33, 0.2));
        e.put(ALIEN_BRUTE.get(), EvoZombie.attributes(55, 10, 0.22, 0.7));
        e.put(ALIEN_ELITE.get(), EvoZombie.attributes(45, 8, 0.28, 0.3));
        e.put(ALIEN_BOSS.get(), EvoZombie.attributes(400, 13, 0.28, 0.9));
    }

    private void spawns(SpawnPlacementRegisterEvent e) {
        for (RegistryObject<EntityType<EvoZombie>> t : List.of(BRUTE, RUNNER, SPITTER, ALPHA,
                ALIEN_CREATURE, ALIEN_HUNTER, ALIEN_BRUTE, ALIEN_ELITE)) {
            e.register(t.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (type, world, reason, pos, random) -> random.nextDouble() < SPAWN_DENSITY.get()
                            && Monster.checkMonsterSpawnRules(type, world, reason, pos, random),
                    SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
