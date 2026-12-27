package cn.blockforge.generated.geargiant1211ngear.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

/**
 * 机械钩爪模型：掌心方块 + 两片可开合的弯爪 + 尾部锁环。
 * 贴图 64x64（textures/entity/hook_claw.png），爪尖朝 -Z（飞行前方）。
 */
public class HookClawModel {
    private final ModelPart root;
    private final ModelPart jawTop;
    private final ModelPart jawBottom;

    public HookClawModel(ModelPart root) {
        this.root = root;
        this.jawTop = root.getChild("jaw_top");
        this.jawBottom = root.getChild("jaw_bottom");
    }

    public static LayerDefinition createBodyLayer() {
        return FoundryLayers.hook_claw();
    }

    /**
     * @param open 爪口开合度：0 = 闭合（已钩住），1 = 大张（飞行中）
     * @param spin 绕行进轴（Z）的翻滚角，制造"旋转飞出"的观感
     */
    public void animate(float open, float spin) {
        this.jawTop.xRot = 0.12F - 0.42F * open;
        this.jawBottom.xRot = -0.12F + 0.42F * open;
        this.root.zRot = spin;
    }

    public void render(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay);
    }
}
