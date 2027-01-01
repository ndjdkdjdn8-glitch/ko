package com.zombieevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zombieevolution.Network;
import com.zombieevolution.ZombieEvolution;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Whole-body moves of players, visible in third person. */
@Mod.EventBusSubscriber(modid = ZombieEvolution.ID, value = Dist.CLIENT)
public final class PlayerAnimations {
    private static final int LENGTH = 12;
    private record Playing(int anim, long start) {}
    private static final Map<UUID, Playing> ACTIVE = new HashMap<>();
    private static final Set<UUID> PUSHED = new HashSet<>();

    public static void start(UUID player, int anim) {
        if (Minecraft.getInstance().level != null) {
            ACTIVE.put(player, new Playing(anim, Minecraft.getInstance().level.getGameTime()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        Playing a = ACTIVE.get(p.getUUID());
        if (a == null) return;
        float t = p.level().getGameTime() - a.start() + e.getPartialTick();
        if (t < 0 || t >= LENGTH) {
            ACTIVE.remove(p.getUUID());
            return;
        }
        float k = t / LENGTH, wave = Mth.sin(k * (float) Math.PI);
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        PUSHED.add(p.getUUID());
        if (a.anim() == Network.ANIM_SPIN) {
            pose.mulPose(Axis.YP.rotationDegrees(360 * k));
        } else if (a.anim() == Network.ANIM_SWEEP) {
            pose.translate(0, -0.25 * wave, 0);
            pose.mulPose(Axis.YP.rotationDegrees(120 * wave));
        } else if (a.anim() == Network.ANIM_TRANSFORM) {
            pose.translate(Mth.sin(t * 5) * 0.05, 0, Mth.cos(t * 6) * 0.05);
        } else {
            // Lean along the direction the player faces.
            float lean = (a.anim() == Network.ANIM_DODGE ? -35 : 40) * wave;
            pose.mulPose(Axis.YP.rotationDegrees(-p.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(lean));
            pose.mulPose(Axis.YP.rotationDegrees(p.getYRot()));
        }
    }

    @SubscribeEvent
    public static void after(RenderPlayerEvent.Post e) {
        if (PUSHED.remove(e.getEntity().getUUID())) e.getPoseStack().popPose();
    }
}
