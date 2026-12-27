package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.ModClientEvents;
import cn.blockforge.generated.geargiant1211ngear.client.fx.FoundryFx;
import cn.blockforge.generated.geargiant1211ngear.client.model.HookClawModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.function.Predicate;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.phys.Vec3;

/**
 * 机械钩爪渲染器：爪尖对准飞行方向，飞行中绕轴翻滚、爪口大张；
 * 两种钩爪共用开合动画和锁链，钩住目标后爪口闭合，朝向发射者。
 */
public final class HookClawRenderer<T extends ThrowableProjectile> extends EntityRenderer<T> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/hook_claw.png");

    private final HookClawModel model;

    private final Predicate<T> isLatched;
    private final float scale;

    public HookClawRenderer(EntityRendererProvider.Context context, Predicate<T> isLatched, float scale) {
        super(context);
        this.isLatched = isLatched;
        this.scale = scale;
        this.model = new HookClawModel(context.bakeLayer(ModClientEvents.HOOK_CLAW_LAYER));
    }

    @Override
    public void render(T entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.35, 0.0);
        float yaw = -Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        boolean latched = isLatched.test(entity);
        if (latched && entity.getOwner() != null) {
            Vec3 face = entity.getOwner().getEyePosition(partialTicks).subtract(entity.getPosition(partialTicks));
            double horiz = Math.max(1.0E-4, Math.sqrt(face.x * face.x + face.z * face.z));
            yaw = (float) (-Mth.atan2(face.x, face.z) * Mth.RAD_TO_DEG);
            pitch = (float) (Mth.atan2(face.y, horiz) * Mth.RAD_TO_DEG);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(scale, scale, scale);
        float spin = latched ? 0.0F : (entity.tickCount + partialTicks) * 0.42F;
        this.model.animate(latched ? 0.0F : 1.0F, spin);
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.render(poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        if (entity.getOwner() != null) {
            var owner = entity.getOwner();
            Vec3 hand = owner.getEyePosition(partialTicks).add(0, -0.48, 0)
                    .add(owner.getViewVector(partialTicks).scale(0.72));
            new FoundryFx(entity, partialTicks, poseStack, bufferSource)
                    .link(entity.getPosition(partialTicks).add(0, 0.35, 0), hand, true);
        }
        super.render(entity, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        var bounds = entity.getOwner() == null ? entity.getBoundingBox() : entity.getBoundingBox().minmax(entity.getOwner().getBoundingBox());
        return entity.shouldRender(x, y, z) && frustum.isVisible(bounds);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TEXTURE;
    }
}
