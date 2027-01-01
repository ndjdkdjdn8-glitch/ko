package com.zombieevolution;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Progress stored in the player's persisted NBT, so it survives death and relog. */
public final class PlayerData {
    public static final String KEY = "zombieevolution";
    public static final int NONE = 0, BRUTE = 1, RUNNER = 2, SPITTER = 3, ALPHA = 4;
    public static final int MAX_ENERGY = 200, MAX_STAMINA = 100;

    public static CompoundTag get(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        CompoundTag data = persisted.getCompound(KEY);
        persisted.put(KEY, data);
        return data;
    }

    public static int stage(Player p) { return get(p).getInt("stage"); }
    public static int branch(Player p) { return get(p).getInt("branch"); }

    /** Branch level 1..5 (0 without a branch). */
    public static int level(Player p) {
        CompoundTag d = get(p);
        if (d.getInt("branch") == NONE) return 0;
        return Math.min(5, 1 + d.getInt("xp") / 100);
    }
}
