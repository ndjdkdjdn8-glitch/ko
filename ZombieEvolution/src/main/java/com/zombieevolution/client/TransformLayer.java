package com.zombieevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zombieevolution.ZombieEvolution;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Changes the player's look with each infection stage: skin overlay, claws, then spikes. */
public class TransformLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation PARTS =
            new ModelLayerLocation(new ResourceLocation(ZombieEvolution.ID, "player_parts"), "main");
    private static final ResourceLocation PARTS_TEXTURE =
            new ResourceLocation(ZombieEvolution.ID, "textures/entity/parts.png");
    private final ModelPart claws, spikes;

    public TransformLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                          EntityModelSet models) {
        super(parent);
        ModelPart root = models.bakeLayer(PARTS);
        claws = root.getChild("claws");
        spikes = root.getChild("spikes");
    }

    public static LayerDefinition createParts() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("claws", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2, 10, -2, 1, 4, 1).addBox(-0.5f, 10, -2, 1, 4, 1).addBox(1, 10, -2, 1, 4, 1), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("spikes", CubeListBuilder.create().texOffs(8, 0)
                .addBox(-3, 1, 2, 2, 2, 3).addBox(1, 1, 2, 2, 2, 3).addBox(-1, 5, 2, 2, 2, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        CompoundTag d = ClientState.get(player.getUUID());
        int stage = Math.min(5, d.getInt("stage"));
        if (stage <= 0 || player.isInvisible()) return;
        int branch = Math.max(0, Math.min(4, d.getInt("branch")));
        float[][] tint = {{1, 1, 1}, {1, 0.5f, 0.5f}, {0.55f, 0.7f, 1}, {0.6f, 1, 0.6f}, {0.8f, 0.55f, 1}};
        float r = tint[branch][0], g = tint[branch][1], b = tint[branch][2];

        VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(
                new ResourceLocation(ZombieEvolution.ID, "textures/entity/stage" + stage + ".png")));
        getParentModel().renderToBuffer(pose, skin, light, OverlayTexture.NO_OVERLAY, r, g, b, 1);

        if (stage < 3) return;
        VertexConsumer extra = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS_TEXTURE));
        on(pose, getParentModel().rightArm, claws, extra, light, r, g, b);
        on(pose, getParentModel().leftArm, claws, extra, light, r, g, b);
        if (stage >= 4) on(pose, getParentModel().body, spikes, extra, light, r, g, b);
    }

    private void on(PoseStack pose, ModelPart anchor, ModelPart part, VertexConsumer buffer, int light,
                    float r, float g, float b) {
        pose.pushPose();
        anchor.translateAndRotate(pose);
        part.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, r, g, b, 1);
        pose.popPose();
    }
}
