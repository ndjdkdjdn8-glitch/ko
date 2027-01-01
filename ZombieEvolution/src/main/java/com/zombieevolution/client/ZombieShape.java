package com.zombieevolution.client;

import com.zombieevolution.ZombieEvolution;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

/** One custom body shape per zombie type and boss. */
public enum ZombieShape {
    ALIEN_CREATURE("alien_creature", 0.8f, 2, 12, 9, 6, 2, 3),
    ALIEN_HUNTER("alien_hunter", 1.05f, 3, 15, 14, 6, 3, 6),
    ALIEN_BRUTE("alien_brute", 1.3f, 6, 13, 10, 13, 4, 3),
    ALIEN_ELITE("alien_elite", 1.15f, 3, 14, 13, 8, 6, 4),
    ALIEN_BOSS("alien_boss", 1.9f, 5, 16, 13, 10, 8, 6),
    // scale, arm width, arm length, leg length, torso width, spikes, claw length
    BRUTE("brute", 1.25f, 6, 14, 12, 12, 2, 2),
    RUNNER("runner", 1.0f, 3, 13, 14, 7, 0, 4),
    SPITTER("spitter", 1.0f, 4, 12, 12, 8, 3, 1),
    ALPHA("alpha", 1.2f, 5, 14, 12, 10, 4, 4),
    BUTCHER("butcher", 1.9f, 7, 15, 12, 14, 2, 3),
    PLAGUE_MOTHER("plague_mother", 1.65f, 4, 13, 12, 12, 6, 2),
    RAVAGER("ravager", 1.55f, 4, 16, 15, 8, 3, 6),
    ALPHA_KING("alpha_king", 2.2f, 6, 15, 12, 12, 8, 5);

    public final float scale;
    public final ModelLayerLocation layer;
    public final ResourceLocation texture;
    private final int armW, armL, legL, torsoW, spikes, claw;

    ZombieShape(String name, float scale, int armW, int armL, int legL, int torsoW, int spikes, int claw) {
        this.scale = scale;
        this.armW = armW;
        this.armL = armL;
        this.legL = legL;
        this.torsoW = torsoW;
        this.spikes = spikes;
        this.claw = claw;
        this.layer = new ModelLayerLocation(new ResourceLocation(ZombieEvolution.ID, name), "main");
        this.texture = new ResourceLocation(ZombieEvolution.ID, "textures/entity/" + name + ".png");
    }

    public LayerDefinition create() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        int hip = 24 - legL, top = hip - 12;

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, top, 0));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(24, 0).addBox(-3, 0, -2, 6, 2, 3),
                PartPose.offsetAndRotation(0, -1, -3, 0.35f, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, top, 0));

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-torsoW / 2f, 0, -2, torsoW, 12, 4),
                PartPose.offset(0, top, 0));
        for (int i = 0; i < spikes; i++) {
            float x = (i % 2 == 0 ? -1 : 1) * (1 + (i / 4) * 2);
            body.addOrReplaceChild("spike" + i, CubeListBuilder.create().texOffs(56, 0).addBox(-1, -1, 0, 2, 2, 4),
                    PartPose.offsetAndRotation(x, 2 + (i % 4) * 2.5f, 1.5f, 0.5f, 0, 0));
        }

        float shoulder = torsoW / 2f;
        // Aliens get a second pair of arms and antennae.
        if (name().startsWith("ALIEN")) {
            for (int side : new int[]{-1, 1}) {
                body.addOrReplaceChild("low_arm" + side, CubeListBuilder.create().texOffs(40, 16)
                                .addBox(-1, 0, -1, 2, 10, 2),
                        PartPose.offsetAndRotation(side * shoulder, 6, 0, -0.4f, 0, -side * 0.6f));
                head.addOrReplaceChild("antenna" + side, CubeListBuilder.create().texOffs(56, 8).addBox(0, -6, 0, 1, 6, 1),
                        PartPose.offsetAndRotation(side * 3, -8, 0, -0.2f, 0, side * 0.4f));
            }
        }
        arm(root, "right_arm", -shoulder, -armW + 1, top, 40, 16);
        arm(root, "left_arm", shoulder, -1, top, 32, 48);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, legL, 4),
                PartPose.offset(-2, hip, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, legL, 4),
                PartPose.offset(2, hip, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private void arm(PartDefinition root, String name, float x, int boxX, int top, int u, int v) {
        PartDefinition arm = root.addOrReplaceChild(name,
                CubeListBuilder.create().texOffs(u, v).addBox(boxX, -2, -armW / 2f, armW, armL, armW),
                PartPose.offset(x, top + 2, 0));
        for (int i = 0; i < 3; i++) {
            arm.addOrReplaceChild("claw" + i, CubeListBuilder.create().texOffs(56, 8).addBox(0, 0, 0, 1, claw, 1),
                    PartPose.offset(boxX + i * (armW - 1) / 2f, armL - 2, -armW / 2f));
        }
    }
}
