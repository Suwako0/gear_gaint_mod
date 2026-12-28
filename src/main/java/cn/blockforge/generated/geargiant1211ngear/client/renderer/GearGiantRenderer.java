package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.fx.FoundryFx;
import cn.blockforge.generated.geargiant1211ngear.client.model.FoundryLayers;
import cn.blockforge.generated.geargiant1211ngear.client.model.GearGiantModel;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class GearGiantRenderer extends MobRenderer<GearGiantEntity, GearGiantModel> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/gear_giant.png");

    private static final ResourceLocation BLADE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/shear_blade.png");
    private final ModelPart blade = FoundryLayers.shear_blade().bakeRoot();

    public GearGiantRenderer(EntityRendererProvider.Context context) {
        // 阴影半径与 2.4 格宽的巨人身体匹配，避免"脚下无影"造成的浮空感
        super(context, new GearGiantModel(GearGiantModel.createBodyLayer().bakeRoot()), 1.4F);
    }

    @Override
    public void render(GearGiantEntity entity, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partial, poses, buffers, light);
        if (entity.plan().move() == GearAttack.Move.SHEAR)
            renderBlades(entity, partial, poses, buffers, light);
        new FoundryFx(entity, partial, poses, buffers).boss(entity, partial);
    }

    private void renderBlades(GearGiantEntity boss, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        GearAttack a = boss.plan();
        double t = a.elapsed(boss.level().getGameTime()) + partial;
        Vec3 anchor = boss.getPosition(partial);
        Vec3 dir = a.direction();
        var vertices = buffers.getBuffer(RenderType.entityCutout(BLADE));
        for (int pass = 0; pass < 2; pass++) {
            double dt = GearAttack.shearTime(pass, t);
            if (dt < -GearAttack.shearWindup(pass) || dt >= 8) continue;
            float extension = (float) Math.clamp(Math.min((dt + GearAttack.shearWindup(pass)) / 5, 1 - dt / 8), 0, 1);
            if (extension == 0) continue;
            for (int i = GearAttack.firstLane(pass); i <= 3; i += 2) {
                Vec3 p = a.lane(i, 0).subtract(anchor);
                stack.pushPose();
                stack.translate(p.x, p.y + GearAttack.bladeHeight(dt), p.z);
                stack.mulPose(Axis.YP.rotation((float) Math.atan2(-dir.z, dir.x)));
                stack.mulPose(Axis.ZP.rotationDegrees(180));
                stack.scale(1, extension, 1);
                // Six interlocking three-block segments span one lane.
                stack.translate(-7.5, 0, 0);
                for (int k = 0; k < 6; k++) {
                    blade.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
                    stack.translate(3, 0, 0);
                }
                stack.popPose();
            }
        }
    }

    @Override
    public boolean shouldRender(GearGiantEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        var bounds = entity.getBoundingBox().inflate(entity.plan().move() == GearAttack.Move.IDLE && !entity.isShieldActive() ? 4 : 50);
        return entity.shouldRender(x, y, z) && frustum.isVisible(bounds);
    }

    @Override
    public ResourceLocation getTextureLocation(GearGiantEntity entity) {
        return TEXTURE;
    }
}
