package com.zombieevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombieevolution.entity.EvoZombie;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class EvoRenderer<T extends EvoZombie> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
    private final ZombieShape shape;

    public EvoRenderer(EntityRendererProvider.Context ctx, ZombieShape shape) {
        super(ctx, new Model<T>(ctx.bakeLayer(shape.layer)), 0.5f * shape.scale);
        this.shape = shape;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) { return shape.texture; }

    @Override
    protected void scale(T entity, PoseStack pose, float partial) {
        pose.scale(shape.scale, shape.scale, shape.scale);
    }

    private static final class Model<T extends EvoZombie> extends HumanoidModel<T> {
        Model(ModelPart root) { super(root); }

        @Override
        public void setupAnim(T e, float swing, float amount, float age, float yaw, float pitch) {
            super.setupAnim(e, swing, amount, age, yaw, pitch);
            AnimationUtils.animateZombieArms(leftArm, rightArm, e.isAggressive(), attackTime, age);
            float bite = net.minecraft.util.Mth.sin(attackTime * (float) Math.PI);
            body.xRot = bite * 0.35f;
            head.xRot += bite * 0.3f;
            head.getChild("jaw").xRot = 0.35f + bite * 0.7f + net.minecraft.util.Mth.sin(age * 0.1f) * 0.05f;
            head.zRot = net.minecraft.util.Mth.sin(age * 0.07f) * 0.05f;

            // Running: lean forward and pump the legs harder.
            if (amount > 0.6f) {
                body.xRot += 0.25f;
                rightLeg.xRot *= 1.25f;
                leftLeg.xRot *= 1.25f;
            }
            // Airborne: legs tucked, claws forward.
            if (!e.onGround() && !e.isInWater()) {
                rightLeg.xRot = -0.9f;
                leftLeg.xRot = -0.4f;
                rightArm.xRot = leftArm.xRot = -2.1f;
            }
            // One-off moves sent by the server.
            float t = age - e.poseStart;
            if (e.pose != 0 && t >= 0 && t < 20) {
                float k = net.minecraft.util.Mth.sin(t / 20f * (float) Math.PI);
                if (e.pose == EvoZombie.ANIM_SLAM) {
                    rightArm.xRot = leftArm.xRot = t < 8 ? -3.0f * (t / 8f) : -3.0f + (t - 8) * 0.4f;
                    body.xRot = t < 8 ? -0.2f : 0.5f * k;
                } else if (e.pose == EvoZombie.ANIM_SPIT) {
                    head.xRot -= 0.6f * k;
                    head.getChild("jaw").xRot = 1.1f * k;
                } else if (e.pose == EvoZombie.ANIM_BLOCK) {
                    rightArm.xRot = leftArm.xRot = -1.7f;
                    rightArm.yRot = -0.8f;
                    leftArm.yRot = 0.8f;
                } else if (e.pose == EvoZombie.ANIM_ROAR) {
                    rightArm.zRot = 1.4f * k;
                    leftArm.zRot = -1.4f * k;
                    head.xRot -= 0.5f * k;
                    head.getChild("jaw").xRot = 1.2f * k;
                }
            }
            // Hurt flinch and death collapse.
            if (e.hurtTime > 0) {
                head.xRot -= e.hurtTime * 0.05f;
                body.xRot -= e.hurtTime * 0.02f;
            }
            if (e.deathTime > 0) {
                float k = Math.min(1f, e.deathTime / 20f);
                rightArm.xRot = leftArm.xRot = -2.8f * k;
                head.xRot = 0.9f * k;
                rightLeg.zRot = 0.5f * k;
                leftLeg.zRot = -0.5f * k;
            } else {
                rightLeg.zRot = leftLeg.zRot = 0;
            }
        }
    }
}
