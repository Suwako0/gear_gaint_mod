package cn.blockforge.generated.geargiant1211ngear.client.model;

import cn.blockforge.generated.geargiant1211ngear.entity.GearlingEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public final class GearlingModel extends HierarchicalModel<GearlingEntity> {
    private final ModelPart root = FoundryLayers.gearling().bakeRoot();
    private final ModelPart chassis = root.getChild("chassis");

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(GearlingEntity entity, float swing, float stride, float age, float yaw, float pitch) {
        float step = Mth.sin(swing * 1.25F) * stride;
        root.getChild("leg_left").xRot = step;
        root.getChild("leg_right").xRot = -step;
        chassis.zRot = step * 0.12F;
        chassis.y = 15 - Math.abs(step) * 0.6F;
        chassis.yRot = Mth.clamp(yaw, -22, 22) * Mth.DEG_TO_RAD;
        chassis.getChild("gear").zRot = age * 0.17F + swing * 0.24F;
    }
}
