package cn.blockforge.generated.geargiant1211ngear.client.model;

import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantAnim;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/**
 * 齿轮巨人模型：安山岩双腿、黄铜躯干、胸口外露的旋转齿轮、肩部排气管与红石眼头部。
 * 动画由两部分驱动：
 * - 待机/行走（呼吸起伏、摆臂、头部环视）按 limbSwing/ageInTicks 计算；
 * - 招式姿势（{@link GearGiantAnim}，服务端同步）在基准姿态上覆盖关键帧，
 *   根据服务端锁定时间采样，多个巨人互不干扰。
 */
public class GearGiantModel extends HierarchicalModel<GearGiantEntity> {
    private static final float DEG = Mth.DEG_TO_RAD;
    private static final float BODY_Y = 3.0F;

    private final ModelPart root;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart body;
    private final ModelPart chestGear;
    private final ModelPart backGear;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final ModelPart head;
    private final ModelPart stackLeft;
    private final ModelPart stackRight;

    public GearGiantModel(ModelPart root) {
        this.root = root;
        this.legLeft = root.getChild("leg_left");
        this.legRight = root.getChild("leg_right");
        this.body = root.getChild("body");
        this.chestGear = this.body.getChild("chest_gear");
        this.backGear = this.body.getChild("back_gear");
        this.armLeft = this.body.getChild("arm_left");
        this.armRight = this.body.getChild("arm_right");
        this.head = this.body.getChild("head");
        this.stackLeft = this.body.getChild("stack_left");
        this.stackRight = this.body.getChild("stack_right");
    }

    public static LayerDefinition createBodyLayer() {
        return FoundryLayers.gear_giant();
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(GearGiantEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        float partial = Mth.clamp(ageInTicks - entity.tickCount, 0, 1);
        GearGiantAnim.Frame frame = GearGiantAnim.sample(entity, partial);
        int pose = frame.pose();
        float pt = frame.elapsed();
        float t = frame.progress();
        boolean staggered = entity.isStaggered();

        // ---------------------------------------------------------------- 基准姿态（呼吸 / 行进步态）
        float bob = Mth.sin(ageInTicks * 0.055F) * 0.25F;
        float stride = Mth.clamp(limbSwingAmount, 0.0F, 1.2F);
        float stepSin = Mth.sin(limbSwing * 0.6662F);
        float stepCos = Mth.cos(limbSwing * 0.6662F);
        // 一个完整步频内身体起伏两次，越跑颠得越沉
        float walkBob = Mth.abs(Mth.sin(limbSwing * 1.3324F)) * 0.55F * stride;

        this.root.zRot = 0.0F;
        this.root.yRot = 0.0F;

        this.body.y = BODY_Y - bob - walkBob;
        this.body.xRot = 0.0F;
        this.body.yRot = 0.0F;
        // 移动惯性俯仰：加速前扑、减速被顶得后仰（用上刻位移推算，客户端也稳定）
        if (entity != null) {
            double dx = entity.getX() - entity.xo;
            double dz = entity.getZ() - entity.zo;
            float yawRad = entity.getYRot() * DEG;
            double ahead = -dx * Mth.sin(yawRad) + dz * Mth.cos(yawRad);
            this.body.xRot += Mth.clamp((float) ahead * 1.1F, -0.06F, 0.1F);
        }
        // 重心随左右落脚交替侧倾
        this.body.zRot = stepCos * 0.055F * stride;

        this.legLeft.xRot = stepCos * 0.62F * stride;
        this.legRight.xRot = -this.legLeft.xRot;
        // 迈步时脚尖外八，重机械踩地的感觉
        this.legLeft.zRot = -0.04F + stepSin * 0.05F * stride;
        this.legRight.zRot = 0.04F - stepSin * 0.05F * stride;
        this.legLeft.yRot = 0.0F;
        this.legRight.yRot = 0.0F;

        float armSway = Mth.sin(ageInTicks * 0.06F) * 0.07F;
        this.armLeft.xRot = armSway - this.legLeft.xRot * 0.8F;
        this.armRight.xRot = -armSway - this.legRight.xRot * 0.8F;
        this.armLeft.yRot = 0.0F;
        this.armRight.yRot = 0.0F;
        this.armLeft.zRot = -0.05F - this.body.zRot * 1.6F;
        this.armRight.zRot = 0.05F - this.body.zRot * 1.6F;

        // 头部反向侧倾稳住视线
        this.head.xRot = headPitch * DEG + Mth.sin(ageInTicks * 0.07F) * 0.02F;
        this.head.yRot = netHeadYaw * DEG;
        this.head.zRot = -this.body.zRot * 0.6F;

        this.stackLeft.xRot = Mth.sin(ageInTicks * 0.09F) * 0.05F;
        this.stackRight.xRot = -this.stackLeft.xRot;
        this.stackLeft.zRot = 0.0F;
        this.stackRight.zRot = 0.0F;

        // 脱战待机时头部缓慢环视
        if (pose == GearGiantAnim.NONE && limbSwingAmount < 0.08F && !staggered) {
            this.head.yRot += Mth.sin(ageInTicks * 0.021F) * 0.3F;
            this.head.xRot += Mth.sin(ageInTicks * 0.033F) * 0.08F;
            this.body.yRot = Mth.sin(ageInTicks * 0.017F) * 0.06F;
        }

        float gait = stepSin * stride;
        float load = pose == GearGiantAnim.TRACTION ? 0.25F + 0.85F * t : staggered ? 0.08F
                : pose == GearGiantAnim.MELEE_WINDUP ? 0.35F + 0.5F * t : 0.24F;
        // ---------------------------------------------------------------- 招式姿势
        switch (pose) {
            case GearGiantAnim.MELEE_WINDUP -> {
                float e = GearGiantAnim.easeOut(t);
                this.armLeft.xRot = Mth.lerp(e, this.armLeft.xRot, -2.45F);
                this.armRight.xRot = Mth.lerp(e, this.armRight.xRot, -2.45F);
                this.armLeft.zRot = Mth.lerp(e, 0.05F, 0.21F);
                this.armRight.zRot = Mth.lerp(e, -0.05F, -0.21F);
                this.body.xRot = -0.14F * e;
                this.body.yRot = 0.42F * e;                   // 拧腰蓄力
                this.body.y += 0.5F * e;
                this.head.xRot = Mth.lerp(e, this.head.xRot, -0.15F);
                this.head.yRot = netHeadYaw * DEG + 0.3F * e;
                this.legLeft.zRot = -0.2F * e;                 // 下盘扎稳
                this.legRight.zRot = 0.2F * e;
                this.stackLeft.xRot = -0.4F * e;
                this.stackRight.xRot = -0.4F * e;
            }
            case GearGiantAnim.MELEE_STRIKE -> {
                float e = GearGiantAnim.easeOut(t);
                // 命中帧之后加一小段"过冲回弹"，砸击更有分量
                float snap = Mth.sin(Mth.clamp((t - 0.5F) / 0.5F, 0.0F, 1.0F) * Mth.PI) * 0.2F;
                this.armLeft.xRot = Mth.lerp(e, -2.45F, 0.3F) + snap;
                this.armRight.xRot = Mth.lerp(e, -2.45F, 0.3F) + snap;
                this.armLeft.zRot = Mth.lerp(e, 0.21F, -0.2F);
                this.armRight.zRot = Mth.lerp(e, -0.21F, 0.2F);
                this.body.xRot = Mth.lerp(e, -0.14F, 0.55F);
                this.body.yRot = Mth.lerp(e, 0.42F, -0.5F);   // 拧腰释放，砸击带转身
                this.body.y += Mth.lerp(e, 0.5F, 1.6F);
                this.head.xRot = Mth.lerp(e, -0.15F, 0.45F);
                this.head.yRot = netHeadYaw * DEG + Mth.lerp(e, 0.3F, -0.4F);
                this.legLeft.xRot = -0.25F * e;
                this.legRight.xRot = 0.35F * e;
                this.legLeft.zRot = -0.2F + 0.1F * e;
                this.legRight.zRot = 0.2F - 0.1F * e;
                this.root.zRot = -Mth.sin(Mth.clamp((t - 0.5F) / 0.5F, 0.0F, 1.0F) * Mth.PI * 2.0F) * 0.014F;
            }
            case GearGiantAnim.MELEE_SWEEP -> {
                // 前 30% 把右臂收到身后，后 70% 横摆甩出，避免姿势跳帧
                float wind = GearGiantAnim.easeOut(Mth.clamp(t / 0.3F, 0.0F, 1.0F));
                float sweep = GearGiantAnim.easeInOut(Mth.clamp((t - 0.3F) / 0.7F, 0.0F, 1.0F));
                this.body.yRot = Mth.lerp(sweep, Mth.lerp(wind, 0.0F, 0.55F), -0.75F);
                this.body.xRot = 0.12F;
                this.armRight.xRot = Mth.lerp(sweep, Mth.lerp(wind, 0.3F, -0.4F), -0.15F);
                this.armRight.zRot = Mth.lerp(sweep, Mth.lerp(wind, 0.2F, 1.35F), 0.18F);
                this.armLeft.xRot = Mth.lerp(sweep, 0.3F, 0.35F);
                this.armLeft.zRot = Mth.lerp(sweep, -0.2F, -0.48F);  // 左臂护在胸前配重
                this.legLeft.xRot = 0.2F * sweep;
                this.legRight.xRot = -0.15F * sweep;
                this.legLeft.zRot = Mth.lerp(sweep, -0.1F, -0.22F);
                this.legRight.zRot = -this.legLeft.zRot;
                this.head.yRot = netHeadYaw * DEG + Mth.lerp(sweep, 0.3F, -0.6F);
                this.body.y += 0.4F * GearGiantAnim.pulse(t, 1.0F);
            }
            case GearGiantAnim.CHARGE_WINDUP, GearGiantAnim.CHARGE_RUSH -> {
                // 同一条时间轴跨过起跑帧，最后五刻刹车并回到普通步态。
                float rush = pose == GearGiantAnim.CHARGE_WINDUP ? pt - frame.length() : pt;
                float brace = GearGiantAnim.easeInOut(1 + rush / GearAttack.Move.RUSH.impact);
                float launch = GearGiantAnim.easeInOut((rush + 3) / 5);
                float brake = GearGiantAnim.easeInOut((rush - GearAttack.RUSH_TICKS) / GearAttack.RUSH_BRAKE_TICKS);
                float weight = brace * (1 - brake);
                float cycle = Mth.clamp(rush, 0, GearAttack.RUSH_TICKS) * Mth.PI / 3;
                float step = Mth.cos(cycle);
                float drive = launch * (1 - brake);
                float lean = 0.35F + 0.18F * launch - 0.45F * brake;

                body.xRot = Mth.lerp(weight, body.xRot, lean);
                body.yRot = (-0.42F + 0.18F * launch + 0.09F * step * launch) * weight;
                body.zRot = Mth.lerp(weight, body.zRot, 0.055F * step);
                body.y = Mth.lerp(weight, body.y, BODY_Y + 1.45F - launch * (0.8F + 0.6F * Mth.abs(Mth.sin(cycle))));
                head.xRot = Mth.lerp(weight, head.xRot, 0.12F - lean);
                head.yRot = Mth.lerp(weight, head.yRot, -body.yRot);
                head.zRot = -body.zRot;

                // 右肩顶在前面，前臂护胸，左臂向后摆动配重。
                armRight.xRot = Mth.lerp(weight, armRight.xRot, -0.78F - 0.47F * launch + step * 0.09F);
                armRight.zRot = Mth.lerp(weight, armRight.zRot, 0.24F);
                armRight.yRot = -0.24F * weight;
                armLeft.xRot = Mth.lerp(weight, armLeft.xRot, 0.48F + launch * (0.45F - 0.32F * step));
                armLeft.zRot = Mth.lerp(weight, armLeft.zRot, -0.32F);
                legLeft.xRot = Mth.lerp(weight, legLeft.xRot, step * (0.35F + 0.44F * launch));
                legRight.xRot = Mth.lerp(weight, legRight.xRot, -step * (0.35F + 0.44F * launch));
                legLeft.zRot = Mth.lerp(weight, legLeft.zRot, -0.15F + 0.08F * launch);
                legRight.zRot = -legLeft.zRot;
                stackLeft.xRot = stackRight.xRot = -(0.6F + 0.59F * launch) * weight;
                root.zRot = Mth.sin(rush * 2.1F) * 0.012F * weight;
                gait = Mth.lerp(weight, gait, Mth.sin(cycle) * launch);
                load += 0.8F * weight - 0.23F * drive;
            }
            case GearGiantAnim.TRACTION -> {
                float rise = GearGiantAnim.easeOut(Math.min(pt / 22, 1));
                float pull = Mth.clamp((pt - 24) / 36, 0, 1);
                float reel = Mth.sin(pull * Mth.PI * 6) * 0.14F;
                armLeft.xRot = armRight.xRot = -rise * (1.35F + pull * 0.35F + reel);
                armLeft.zRot = -rise * (1.4F - pull * 1.2F);
                armRight.zRot = -armLeft.zRot;
                body.xRot = 0.22F * rise - 0.5F * pull;
                body.y += 1.1F * rise;
                legLeft.zRot = -0.24F * rise;
                legRight.zRot = -legLeft.zRot;
                stackLeft.xRot = stackRight.xRot = -0.55F * pull;
            }
            case GearGiantAnim.POUND -> {
                // Drop both pistons on the damage tick, then return to the idle pose.
                float raised = GearGiantAnim.easeOut((pt + 20) / 16) * (1 - GearGiantAnim.easeInOut((pt + 4) / 5));
                float recoil = GearGiantAnim.easeOut((pt + 3) / 4) * (1 - GearGiantAnim.easeOut(pt / 12));
                armLeft.xRot = armRight.xRot = -2.8F * raised - 0.85F * recoil;
                armLeft.zRot = -0.55F * raised;
                armRight.zRot = -armLeft.zRot;
                body.xRot = -0.25F * raised + 0.68F * recoil;
                body.y += -1.5F * raised + 3.5F * recoil;
                head.xRot = -0.4F * recoil;
                root.zRot = Mth.sin(pt * 2) * recoil * 0.045F;
            }
            case GearGiantAnim.SHEAR_LEFT, GearGiantAnim.SHEAR_RIGHT -> {
                float wind = GearGiantAnim.easeOut((pt + 24) / 18);
                float cut = GearGiantAnim.easeInOut((pt + 4) / 6);
                float reach = wind * (1 - GearGiantAnim.easeInOut(pt / 12));
                float swing = (1.1F - 1.85F * cut) * reach;
                boolean left = pose == GearGiantAnim.SHEAR_LEFT;
                var arm = left ? armLeft : armRight;
                arm.xRot = -1.48F * reach;
                arm.yRot = left ? swing : -swing;
                body.yRot = (left ? 0.55F : -0.55F) * swing;
                body.xRot = 0.35F * cut * reach;
                head.yRot = -body.yRot;
            }
            case GearGiantAnim.SPIN -> {
                float extend = GearGiantAnim.easeOut(Mth.clamp(t / 0.045F, 0.0F, 1.0F)); // 起手先展臂再起飞
                this.root.yRot = -(float) GearAttack.rotation(t);
                this.armLeft.xRot = Mth.sin(pt * 0.7F) * 0.15F * extend;
                this.armRight.xRot = -this.armLeft.xRot;
                this.armLeft.zRot = -(1.62F + Mth.sin(pt * 1.4F) * 0.08F) * extend; // 平展的双臂随风颤动
                this.armRight.zRot = -this.armLeft.zRot;
                this.body.yRot = Mth.sin(pt * 0.8F) * 0.12F;
                this.body.zRot = Mth.sin(pt * 0.4F) * 0.05F * extend;
                this.body.y = BODY_Y - 0.4F * extend - Mth.abs(Mth.sin(pt * 0.8F)) * 0.4F * extend;
                this.legLeft.xRot = Mth.sin(pt * 0.8F) * 0.35F * extend;
                this.legRight.xRot = -this.legLeft.xRot;
                this.stackLeft.zRot = 0.3F * extend;
                this.stackRight.zRot = -0.3F * extend;
                this.head.yRot = 0;
            }
            case GearGiantAnim.BARRAGE -> {
                int wave = GearAttack.salvoWave(pt);
                float dt = pt - GearAttack.volleyTick(wave);
                float lift = GearGiantAnim.easeOut((dt + 16) / 9);
                float recoil = GearGiantAnim.pulse(Mth.clamp(dt / 6, 0, 1), 0.5F);
                float settle = 1 - GearGiantAnim.easeInOut((dt - 2) / 4);
                float drive = lift * settle;
                if (wave == 2) {
                    float tail = GearAttack.fireTick(wave, 0) - GearAttack.volleyTick(wave);
                    drive = lift * (1 - GearGiantAnim.easeInOut((dt - tail) / 6));
                    if (dt >= 0 && dt < tail)
                        recoil = 0.48F * Mth.sin((dt % 3) / 3 * Mth.PI);
                    else recoil = GearGiantAnim.pulse(Mth.clamp((dt - tail) / 6, 0, 1), 0.5F);
                    armLeft.xRot = armRight.xRot = -2.55F * drive + recoil * 0.95F;
                    armLeft.zRot = -0.95F * drive;
                    armRight.zRot = -armLeft.zRot;
                    body.xRot = -0.24F * drive + 0.6F * recoil;
                    body.y += 1.9F * recoil;
                } else {
                    float punch = -1.46F * drive - 0.34F * recoil;
                    armRight.xRot = wave == 0 ? punch : -0.58F;
                    armLeft.xRot = wave == 1 ? punch : -0.58F;
                    body.yRot = (wave == 0 ? -1 : 1) * (0.32F * drive - 0.5F * recoil);
                    body.xRot = 0.18F * drive - 0.38F * recoil;
                }
                legLeft.zRot = -0.2F;
                legRight.zRot = 0.2F;
                stackLeft.xRot = stackRight.xRot = -0.35F - 0.48F * recoil;
            }
            case GearGiantAnim.STEAM -> {
                float e = GearGiantAnim.easeOut(t);
                this.armLeft.xRot = Mth.lerp(e, this.armLeft.xRot, -2.6F);
                this.armRight.xRot = Mth.lerp(e, this.armRight.xRot, -2.6F);
                this.armLeft.zRot = 0.48F * e;
                this.armRight.zRot = -0.48F * e;
                this.head.xRot = -0.45F * e;
                this.body.xRot = -0.12F * e;
                this.body.y -= 0.5F * e;
                this.stackLeft.xRot = -0.7F * e;               // 排气管外张泄压
                this.stackRight.xRot = -0.7F * e;
                this.stackLeft.zRot = -0.5F * e;
                this.stackRight.zRot = 0.5F * e;
                this.legLeft.xRot = Mth.sin(pt * 2.0F) * 0.05F;
                this.legRight.xRot = -this.legLeft.xRot;
                this.legLeft.zRot = -0.25F * e;                 // 马步抗冲击
                this.legRight.zRot = 0.25F * e;
                this.root.zRot = Mth.sin(pt * 2.6F) * 0.02F * e;
            }
            case GearGiantAnim.BEAM_WARM -> {
                float e = GearGiantAnim.easeOut(t);
                this.armRight.xRot = Mth.lerp(e, this.armRight.xRot, -1.75F) + Mth.sin(pt * 0.9F) * 0.05F * e;
                this.armRight.zRot = -0.25F * e;
                this.armLeft.xRot = Mth.lerp(e, this.armLeft.xRot, 1.0F);
                this.armLeft.zRot = 0.3F * e;
                this.body.xRot = 0.15F * e;
                this.body.yRot = Mth.sin(pt * 0.5F) * 0.08F * e;  // 炮口缓慢寻的
                this.head.xRot = headPitch * DEG * 1.6F;
                this.stackLeft.xRot = -0.35F * e;
                this.stackRight.xRot = -0.35F * e;
            }
            case GearGiantAnim.BEAM_FIRE -> {
                this.armRight.xRot = -0.3F + Mth.sin(pt * 1.7F) * 0.05F;
                this.armRight.zRot = -0.18F;
                this.armLeft.xRot = 0.9F;
                this.armLeft.zRot = 0.35F;
                this.body.xRot = 0.22F + Mth.sin(pt * 1.1F) * 0.02F;
                this.body.yRot = Mth.sin(pt * 0.45F) * 0.1F;      // 光束横扫追踪
                this.body.y += 0.3F;                            // 被后坐力顶得后坐
                this.head.xRot = headPitch * DEG * 1.6F + Mth.sin(pt * 2.3F) * 0.02F;
                this.legLeft.xRot = 0.15F;
                this.legRight.xRot = -0.1F;
                this.stackLeft.xRot = -0.55F;
                this.stackRight.xRot = -0.55F;
                this.stackLeft.zRot = -0.2F;
                this.stackRight.zRot = 0.2F;
            }
            case GearGiantAnim.STOMP -> {
                float lift = GearGiantAnim.pulse(t, 0.5F);       // 抬腿-跺下-回位
                float dip = GearGiantAnim.pulse(Mth.clamp((t - 0.35F) / 0.45F, 0.0F, 1.0F), 1.0F) * 1.8F;
                float shock = Mth.clamp((t - 0.5F) / 0.5F, 0.0F, 1.0F); // 落地后的余震
                this.legRight.xRot = -1.1F * lift + 0.3F * shock * Mth.sin(shock * 9.0F);
                this.legRight.yRot = 0.15F * lift;
                this.legLeft.xRot = -0.25F * lift;
                this.body.y = this.body.y - 1.0F * lift + dip;
                this.body.xRot = -0.2F * lift + 0.3F * (dip * 0.5F);
                this.body.zRot = Mth.sin(shock * Mth.PI * 2.0F) * 0.03F * (1.0F - shock);
                this.armLeft.xRot = -0.5F * lift;
                this.armLeft.zRot = -0.9F * lift;                // 抬臂保持平衡
                this.armRight.xRot = -0.5F * lift;
                this.armRight.zRot = 0.9F * lift;
                this.head.xRot = 0.3F * lift;
                this.root.zRot = Mth.sin(pt * 1.9F) * 0.012F * lift
                        + Mth.sin(shock * Mth.PI * 3.0F) * 0.02F * (1.0F - shock);
            }
            case GearGiantAnim.HOOK_WINDUP -> {
                float e = GearGiantAnim.easeOut(t);
                float tremble = Mth.sin(pt * 2.6F) * 0.04F * e;      // 爪仓张合的震颤
                this.body.yRot = -0.6F * e;                           // 大幅侧身，亮出右肩
                this.body.xRot = 0.18F * e;
                this.body.y += 0.4F * e;
                // 右臂像掷标枪一样拉过头顶后方，链索已绷紧
                this.armRight.xRot = Mth.lerp(e, this.armRight.xRot, 1.55F) + tremble;
                this.armRight.zRot = Mth.lerp(e, this.armRight.zRot, -0.55F);
                this.armRight.yRot = -0.35F * e;
                // 左臂前伸虚指目标，压住整条链线
                this.armLeft.xRot = Mth.lerp(e, this.armLeft.xRot, -0.95F);
                this.armLeft.zRot = Mth.lerp(e, this.armLeft.zRot, 0.25F);
                this.head.yRot = netHeadYaw * DEG - 0.5F * e;         // 全程死盯猎物
                this.head.xRot = headPitch * DEG * 1.3F - 0.1F * e;
                // 弓步蓄力：右脚在前、左脚蹬地
                this.legRight.xRot = -0.28F * e;
                this.legLeft.xRot = 0.32F * e;
                this.legLeft.zRot = -0.14F * e;
                this.legRight.zRot = 0.1F * e;
                this.stackLeft.xRot = -0.35F * e;
                this.stackRight.xRot = -0.6F * e;                     // 右侧排气管前倾泄压
                this.root.zRot = Mth.sin(pt * 3.3F) * 0.012F * e;
            }
            case GearGiantAnim.HOOK_THROW -> {
                // 前 60% 加速挥臂（easeIn 越甩越快），后 40% 顺势落定
                float e = t < 0.6F ? (float) Math.pow(t / 0.6F, 1.7) : 1.0F;
                float follow = Mth.clamp((t - 0.6F) / 0.4F, 0.0F, 1.0F);
                this.body.yRot = Mth.lerp(e, -0.6F, 0.42F);           // 全身拧转带动甩臂
                this.body.xRot = Mth.lerp(e, 0.18F, 0.34F);
                this.body.y += Mth.lerp(e, 0.4F, -0.5F);              // 出手瞬间重心沉下去
                this.armRight.xRot = Mth.lerp(e, 1.55F, -1.25F)
                        + Mth.sin(follow * Mth.PI) * 0.2F;            // 脱手帧的过冲回弹
                this.armRight.zRot = Mth.lerp(e, -0.55F, 0.1F);
                this.armRight.yRot = Mth.lerp(e, -0.35F, 0.15F);
                this.armLeft.xRot = Mth.lerp(e, -0.95F, 0.6F);        // 左臂收拢配重
                this.armLeft.zRot = Mth.lerp(e, 0.25F, 0.5F);
                this.head.yRot = netHeadYaw * DEG + Mth.lerp(e, -0.5F, 0.1F);
                this.head.xRot = headPitch * DEG + Mth.lerp(e, -0.1F, 0.3F); // 目光追着爪头
                this.legRight.xRot = Mth.lerp(e, -0.28F, 0.12F);      // 后脚蹬地踢起
                this.legLeft.xRot = Mth.lerp(e, 0.32F, -0.35F);       // 前脚跨步落地
                this.root.zRot = -0.02F * e;
                this.stackRight.xRot = Mth.lerp(e, -0.6F, 0.25F);     // 后坐把排气管顶得倒吹
            }
            case GearGiantAnim.HOOK_PULL -> {
                float e = GearGiantAnim.easeOut(Math.min(1.0F, t * 3.0F));
                float phase = pt * 0.8F;
                float left = Mth.sin(phase);                          // 双臂交替倒链
                float right = Mth.sin(phase + Mth.PI);
                this.armLeft.xRot = Mth.lerp(e, this.armLeft.xRot, -1.05F + left * 0.55F);
                this.armRight.xRot = Mth.lerp(e, this.armRight.xRot, -1.05F + right * 0.55F);
                this.armLeft.zRot = Mth.lerp(e, this.armLeft.zRot, 0.26F - Math.max(0.0F, left) * 0.2F);
                this.armRight.zRot = Mth.lerp(e, this.armRight.zRot, -0.26F - Math.max(0.0F, right) * 0.2F);
                this.body.yRot = right * 0.16F * e;                   // 肩背随收链交替甩
                this.body.xRot = Mth.lerp(e, this.body.xRot, -0.3F - Math.max(0.0F, right) * 0.07F);
                this.body.y += Mth.lerp(e, 0.0F, 0.8F) + Math.max(left, right) * 0.35F;
                this.legLeft.xRot = Mth.lerp(e, this.legLeft.xRot, 0.45F);
                this.legRight.xRot = Mth.lerp(e, this.legRight.xRot, -0.32F);
                this.legLeft.zRot = -0.18F;
                this.legRight.zRot = 0.18F;
                this.head.xRot = Mth.lerp(e, this.head.xRot, 0.4F + Mth.sin(phase * 2.0F) * 0.04F);
                this.stackLeft.xRot = -0.55F * e;
                this.stackRight.xRot = -0.55F * e;
                this.root.zRot = Mth.sin(phase * 2.0F + 1.2F) * 0.01F * e; // 用力时的整体震颤
            }
            default -> {
            }
        }

        // ---------------------------------------------------------------- 硬直覆盖（转阶段时最优先）
        if (staggered) {
            this.root.zRot = Mth.sin(ageInTicks * 0.9F) * 0.06F;
            this.body.xRot = 0.2F + Mth.sin(ageInTicks * 0.4F) * 0.03F;
            this.body.y += 1.2F;                                 // 瘫沉地矮下半截
            this.head.xRot = 0.55F;
            this.head.zRot = Mth.sin(ageInTicks * 0.7F) * 0.06F; // 脑袋无力地晃
            this.armLeft.xRot = 1.1F + Mth.sin(ageInTicks * 0.5F) * 0.1F;
            this.armRight.xRot = 1.1F - Mth.sin(ageInTicks * 0.5F) * 0.1F;
            this.armLeft.zRot = -0.4F;                            // 双臂垮开
            this.armRight.zRot = 0.4F;
            this.legLeft.xRot = 0.25F;                           // 膝盖打软
            this.legRight.xRot = 0.25F;
            this.stackLeft.xRot = 0.3F;
            this.stackRight.xRot = 0.3F;
        }

        if (entity.isWaking() || entity.isPhaseInvulnerable()) {
            body.xRot = -0.13F;
            head.xRot = -0.24F;
            armLeft.zRot = -1.1F;
            armRight.zRot = 1.1F;
            stackLeft.zRot = 0.2F;
            stackRight.zRot = -0.2F;
        }
        articulate(armLeft, legLeft, "left", load, gait);
        articulate(armRight, legRight, "right", load, -gait);
        chestGear.zRot = entity.gearAngle(partial);
        backGear.zRot = -chestGear.zRot * 1.125F;
    }

    private static void articulate(ModelPart arm, ModelPart leg, String side, float load, float step) {
        ModelPart elbow = arm.getChild("forearm_" + side);
        elbow.xRot = -load - Math.max(0, step) * 0.18F;
        elbow.getChild("hand_" + side).xRot = load * 0.45F;
        ModelPart shin = leg.getChild("shin_" + side);
        shin.xRot = Math.max(0, step) * 0.46F;
        shin.getChild("foot_" + side).xRot = -shin.xRot * 0.6F;
    }
}
