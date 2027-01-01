package com.zombieevolution;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class NeedleItem extends Item {
    public enum Kind { INFECT, BRUTE, RUNNER, SPITTER, ALPHA, CURE }

    private final Kind kind;

    public NeedleItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        CompoundTag d = PlayerData.get(sp);
        int stage = d.getInt("stage");
        String error = null;
        switch (kind) {
            case INFECT -> {
                if (stage > 0) error = "msg.zombieevolution.already";
                else { d.putInt("stage", 1); d.putInt("infection", 0); }
            }
            case CURE -> {
                // Stages 4 and 5 are permanent.
                if (stage == 0 || stage > 3) error = "msg.zombieevolution.nocure";
                else { d.putInt("stage", 0); d.putInt("infection", 0); }
            }
            default -> {
                if (stage < 5) error = "msg.zombieevolution.needfull";
                else {
                    if (d.getInt("branch") != kind.ordinal()) d.putInt("xp", 0);
                    d.putInt("branch", kind.ordinal());
                    d.putInt("selected", 0);
                }
            }
        }
        if (error != null) {
            sp.displayClientMessage(Component.translatable(error), true);
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, sp.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 0.6f, 1.4f);
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        GameEvents.applyStats(sp);
        Network.sync(sp);
        return InteractionResultHolder.consume(stack);
    }
}
