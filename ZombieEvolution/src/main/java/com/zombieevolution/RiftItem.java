package com.zombieevolution;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Travels between the overworld and the infected world that holds the mod biomes. */
public class RiftItem extends Item {
    public static final ResourceKey<Level> WASTELAND =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(ZombieEvolution.ID, "wasteland"));

    public RiftItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.success(stack);
        ServerLevel target = p.server.getLevel(p.level().dimension() == WASTELAND ? Level.OVERWORLD : WASTELAND);
        if (target == null) {
            p.displayClientMessage(Component.translatable("msg.zombieevolution.nodimension"), false);
            return InteractionResultHolder.fail(stack);
        }
        int x = p.getBlockX(), z = p.getBlockZ();
        target.getChunk(x >> 4, z >> 4); // generate before asking for the height
        int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos floor = new BlockPos(x, y - 1, z);
        // Never drop the player into lava or the void.
        if (y <= target.getMinBuildHeight() + 1 || !target.getFluidState(floor).isEmpty()) {
            target.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.BLACKSTONE.defaultBlockState());
            y = floor.getY() + 1;
        }
        p.teleportTo(target, x + 0.5, y, z + 0.5, p.getYRot(), p.getXRot());
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4));
        p.getCooldowns().addCooldown(this, 200);
        GameEvents.applyStats(p);
        Network.sync(p);
        return InteractionResultHolder.consume(stack);
    }
}
