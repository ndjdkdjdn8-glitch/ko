package com.zombieevolution;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small generated landmarks: ruined buildings, alien crash sites and infected nests. */
public class ZoneFeature extends Feature<NoneFeatureConfiguration> {
    public enum Kind { RUIN, CRASH, NEST }

    private static final ResourceLocation LOOT = new ResourceLocation(ZombieEvolution.ID, "chests/zone");
    private final Kind kind;

    public ZoneFeature(Kind kind) {
        super(NoneFeatureConfiguration.CODEC);
        this.kind = kind;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos o = ctx.origin();
        RandomSource r = ctx.random();
        BlockState ground = level.getBlockState(o.below());
        if (!ground.getFluidState().isEmpty() || ground.isAir()) return false;
        switch (kind) {
            case RUIN -> ruin(level, o, r);
            case CRASH -> crash(level, o, r);
            case NEST -> nest(level, o, r);
        }
        return true;
    }

    private void ruin(WorldGenLevel level, BlockPos o, RandomSource r) {
        int w = 3 + r.nextInt(2), floors = 1 + r.nextInt(3);
        for (int x = -w; x <= w; x++) {
            for (int z = -w; z <= w; z++) {
                setBlock(level, o.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState());
                boolean edge = Math.abs(x) == w || Math.abs(z) == w;
                // Walls are broken at random heights.
                int top = edge ? 1 + r.nextInt(floors * 4) : 0;
                for (int y = 0; y < top; y++) {
                    if (z == w && x == 0 && y < 2) continue;
                    BlockState s = y % 4 == 2 && (x + z) % 2 == 0 ? Blocks.IRON_BARS.defaultBlockState()
                            : r.nextInt(3) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                            : Blocks.BRICKS.defaultBlockState();
                    setBlock(level, o.offset(x, y, z), s);
                }
                if (!edge && r.nextInt(8) == 0) setBlock(level, o.offset(x, 0, z), Blocks.COBBLESTONE_SLAB.defaultBlockState());
            }
        }
        chest(level, o.offset(w - 1, 0, -w + 1), r);
    }

    private void crash(WorldGenLevel level, BlockPos o, RandomSource r) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                int d = x * x + z * z;
                if (d > 27) continue;
                setBlock(level, o.offset(x, -1, z), d < 9 ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                        : Blocks.END_STONE.defaultBlockState());
                if (d >= 18 && d <= 27 && r.nextInt(3) == 0) {
                    for (int y = 0; y <= r.nextInt(3); y++) setBlock(level, o.offset(x, y, z), Blocks.PURPUR_PILLAR.defaultBlockState());
                }
            }
        }
        for (int y = 0; y < 5; y++) setBlock(level, o.offset(0, y, -2), Blocks.END_ROD.defaultBlockState());
        chest(level, o.offset(0, 0, 1), r);
    }

    private void nest(WorldGenLevel level, BlockPos o, RandomSource r) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int d = x * x + z * z;
                if (d > 10) continue;
                setBlock(level, o.offset(x, -1, z), Blocks.SCULK.defaultBlockState());
                if (d > 4 && r.nextBoolean()) setBlock(level, o.offset(x, 0, z), Blocks.BONE_BLOCK.defaultBlockState());
                else if (d > 0 && r.nextInt(5) == 0) setBlock(level, o.offset(x, 0, z), Blocks.COBWEB.defaultBlockState());
            }
        }
        chest(level, o, r);
    }

    private void chest(WorldGenLevel level, BlockPos pos, RandomSource r) {
        setBlock(level, pos, Blocks.CHEST.defaultBlockState());
        RandomizableContainerBlockEntity.setLootTable(level, r, pos, LOOT);
    }
}
