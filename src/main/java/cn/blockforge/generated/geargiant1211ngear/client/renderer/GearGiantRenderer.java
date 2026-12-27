package cn.blockforge.generated.geargiant1211ngear.client.renderer;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.client.fx.FoundryFx;
import cn.blockforge.generated.geargiant1211ngear.client.model.GearGiantModel;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class GearGiantRenderer extends MobRenderer<GearGiantEntity, GearGiantModel> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "textures/entity/gear_giant.png");

    public GearGiantRenderer(EntityRendererProvider.Context context) {
        // 阴影半径与 2.4 格宽的巨人身体匹配，避免"脚下无影"造成的浮空感
        super(context, new GearGiantModel(GearGiantModel.createBodyLayer().bakeRoot()), 1.4F);
    }

    @Override
    public void render(GearGiantEntity entity, float yaw, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partial, poses, buffers, light);
        new FoundryFx(entity, partial, poses, buffers).boss(entity, partial);
    }

    @Override
    public boolean shouldRender(GearGiantEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        var bounds = entity.getBoundingBox().inflate(entity.plan().move() == GearAttack.Move.IDLE ? 4 : 50);
        return entity.shouldRender(x, y, z) && frustum.isVisible(bounds);
    }

    @Override
    public ResourceLocation getTextureLocation(GearGiantEntity entity) {
        return TEXTURE;
    }
}
