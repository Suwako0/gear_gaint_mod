package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.fx.FoundryFx;
import cn.blockforge.generated.geargiant1211ngear.client.model.FoundryLayers;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class GearProjectileRenderer extends EntityRenderer<GearProjectileEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/gear_projectile.png");
    private final ModelPart gear = FoundryLayers.gear_projectile().bakeRoot();

    public GearProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(GearProjectileEntity entity, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        poses.pushPose();
        var velocity = entity.getDeltaMovement();
        poses.mulPose(Axis.YP.rotation((float) Math.atan2(velocity.x, velocity.z)));
        poses.mulPose(Axis.XP.rotation((float) -Math.atan2(velocity.y, velocity.horizontalDistance())));
        float scale = entity.isOvercharged() ? 1.6F : 1.23F;
        poses.scale(scale, scale, scale);
        poses.mulPose(Axis.ZP.rotation((entity.tickCount + partial) * (entity.isOvercharged() ? -0.91F : 0.73F)));
        gear.render(poses, buffers.getBuffer(RenderType.entityCutout(TEXTURE)),
                entity.isOvercharged() ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
        poses.popPose();
        new FoundryFx(entity, partial, poses, buffers).flyingGear(entity);
        super.render(entity, yaw, partial, poses, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(GearProjectileEntity entity) { return TEXTURE; }
}
