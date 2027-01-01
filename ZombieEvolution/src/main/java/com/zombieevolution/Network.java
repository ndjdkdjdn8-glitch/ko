package com.zombieevolution;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class Network {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ZombieEvolution.ID, "main"), () -> "3", "3"::equals, "3"::equals);

    public static final int USE = 0, CYCLE = 1, GRAB = 2, DODGE = 3, RECRUIT = 4, COMMAND = 5,
            HEAVY = 6, SWEEP = 7, SPIN = 8, BLOCK = 9, RAGE = 10;
    /** SET_ARMY + mode (0..4) picks an army order directly. */
    public static final int SET_ARMY = 100;
    public static final int ANIM_HEAVY = 1, ANIM_SPIN = 2, ANIM_SWEEP = 3, ANIM_DODGE = 4, ANIM_TRANSFORM = 5;

    public static void register() {
        CHANNEL.registerMessage(0, Action.class, Action::encode, Action::decode, Action::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, Anim.class, Anim::encode, Anim::decode, Anim::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, Sync.class, Sync::encode, Sync::decode, Sync::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void animate(ServerPlayer p, int anim) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Anim(p.getUUID(), anim));
    }

    public record Anim(UUID player, int anim) {
        void encode(FriendlyByteBuf b) { b.writeUUID(player); b.writeVarInt(anim); }
        static Anim decode(FriendlyByteBuf b) { return new Anim(b.readUUID(), b.readVarInt()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.zombieevolution.client.PlayerAnimations.start(player, anim)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void send(int action) { send(action, 0, 0); }

    public static void send(int action, float strafe, float forward) {
        CHANNEL.sendToServer(new Action(action, strafe, forward));
    }

    public static void sync(ServerPlayer p) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new Sync(p.getUUID(), PlayerData.get(p).copy()));
    }

    public static void syncTo(ServerPlayer viewer, Player subject) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
                new Sync(subject.getUUID(), PlayerData.get(subject).copy()));
    }

    public record Action(int id, float strafe, float forward) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeFloat(strafe);
            b.writeFloat(forward);
        }
        static Action decode(FriendlyByteBuf b) { return new Action(b.readVarInt(), b.readFloat(), b.readFloat()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && p.isAlive() && !p.isSpectator()) Abilities.action(p, id, clamp(strafe), clamp(forward));
            });
            ctx.get().setPacketHandled(true);
        }
        private static float clamp(float v) { return Float.isFinite(v) ? Math.max(-1, Math.min(1, v)) : 0; }
    }

    public record Sync(UUID player, CompoundTag data) {
        void encode(FriendlyByteBuf b) { b.writeUUID(player); b.writeNbt(data); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readUUID(), b.readNbt()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.zombieevolution.client.ClientState.put(player, data)));
            ctx.get().setPacketHandled(true);
        }
    }
}
