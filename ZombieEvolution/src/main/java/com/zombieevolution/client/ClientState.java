package com.zombieevolution.client;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientState {
    private static final Map<UUID, CompoundTag> DATA = new HashMap<>();

    public static void put(UUID id, CompoundTag tag) { DATA.put(id, tag); }
    public static CompoundTag get(UUID id) { return DATA.getOrDefault(id, new CompoundTag()); }
}
