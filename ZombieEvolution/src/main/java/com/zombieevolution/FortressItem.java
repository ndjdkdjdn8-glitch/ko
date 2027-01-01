package com.zombieevolution;

import com.zombieevolution.entity.EvoZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the Alpha Fortress: walls, towers, throne room, storage and guards. */
public class FortressItem extends Item {
    private static final int R = 10;

    public FortressItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !(ctx.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (PlayerData.branch(p) != PlayerData.ALPHA) {
            p.displayClientMessage(Component.translatable("msg.zombieevolution.alphaonly"), true);
            return InteractionResult.FAIL;
        }
        BlockPos c = ctx.getClickedPos();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 0, R))) {
            if (level.getBlockEntity(pos) != null || !level.mayInteract(p, pos)) {
                p.displayClientMessage(Component.translatable("msg.zombieevolution.nospace"), true);
                return InteractionResult.FAIL;
            }
        }
        // Refuse to overwrite existing builds: everything above the floor must be replaceable.
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-R, 1, -R), c.offset(R, 8, R))) {
            if (!level.getBlockState(pos).canBeReplaced() || !level.mayInteract(p, pos)) {
                p.displayClientMessage(Component.translatable("msg.zombieevolution.nospace"), true);
                return InteractionResult.FAIL;
            }
        }
        BlockState wall = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                set(level, c.offset(x, 0, z), Blocks.BLACKSTONE.defaultBlockState());
                boolean edge = ax == R || az == R;
                boolean tower = ax >= R - 2 && az >= R - 2;
                boolean gate = z == R && ax <= 1;
                if (edge && !gate) {
                    for (int y = 1; y <= 4; y++) {
                        set(level, c.offset(x, y, z), y == 3 && (x + z) % 3 == 0
                                ? Blocks.PURPLE_STAINED_GLASS.defaultBlockState() : wall);
                    }
                    if ((x + z) % 2 == 0) set(level, c.offset(x, 5, z), wall);
                }
                if (tower && (ax == R - 2 || az == R - 2 || edge)) {
                    for (int y = 1; y <= 7; y++) set(level, c.offset(x, y, z), wall);
                }
            }
        }
        for (int x = -2; x <= 2; x++) set(level, c.offset(x, 1, -R + 3), Blocks.PURPUR_BLOCK.defaultBlockState());
        set(level, c.offset(0, 2, -R + 3), Blocks.PURPUR_STAIRS.defaultBlockState());
        set(level, c.offset(0, 2, -R + 2), Blocks.PURPUR_PILLAR.defaultBlockState());
        set(level, c.offset(0, 3, -R + 2), Blocks.PURPUR_PILLAR.defaultBlockState());
        for (int x : new int[]{-6, 6}) {
            set(level, c.offset(x, 1, -6), Blocks.CHEST.defaultBlockState());
            set(level, c.offset(x, 1, 6), Blocks.SOUL_LANTERN.defaultBlockState());
            EvoZombie guard = ZombieEvolution.BRUTE.get().spawn(level, c.offset(x / 2, 1, 4), MobSpawnType.MOB_SUMMONED);
            if (guard != null) guard.recruit(p.getUUID());
        }
        GameEvents.award(p, "zombie_king");
        if (!p.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
    }
}
