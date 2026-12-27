package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.fx.FoundryFx;
import cn.blockforge.generated.geargiant1211ngear.client.model.GearlingModel;
import cn.blockforge.generated.geargiant1211ngear.entity.GearlingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class GearlingRenderer extends MobRenderer<GearlingEntity, GearlingModel> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/gearling.png");

    public GearlingRenderer(EntityRendererProvider.Context context) {
        super(context, new GearlingModel(), 0.5F);
    }

    @Override
    public void render(GearlingEntity entity, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partial, poses, buffers, light);
        var giant = entity.linkedGiant();
        if (giant != null) {
            new FoundryFx(entity, partial, poses, buffers).link(entity.getPosition(partial).add(0, 0.8, 0),
                    giant.getPosition(partial).add(0, 2.1, 0), false);
        }
    }

    @Override
    public boolean shouldRender(GearlingEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        var bounds = entity.linkedGiant() == null ? entity.getBoundingBox() : entity.getBoundingBox().minmax(entity.linkedGiant().getBoundingBox());
        return entity.shouldRender(x, y, z) && frustum.isVisible(bounds);
    }

    @Override
    public ResourceLocation getTextureLocation(GearlingEntity entity) {
        return TEXTURE;
    }
}
