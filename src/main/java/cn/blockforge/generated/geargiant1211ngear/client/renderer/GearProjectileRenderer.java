package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.model.FoundryLayers;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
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
        poses.translate(0, 0.25, 0);
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.mulPose(Axis.XP.rotationDegrees(35));
        poses.mulPose(Axis.ZP.rotation((entity.tickCount + partial) * 0.6F));
        gear.render(poses, buffers.getBuffer(RenderType.entityCutout(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        poses.popPose();
        super.render(entity, yaw, partial, poses, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(GearProjectileEntity entity) { return TEXTURE; }
}
