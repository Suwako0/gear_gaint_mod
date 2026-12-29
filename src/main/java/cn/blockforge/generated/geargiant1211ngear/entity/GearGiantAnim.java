package cn.blockforge.generated.geargiant1211ngear.entity;

import net.minecraft.util.Mth;

/** 动画、预警与伤害均相对同一招式起始刻计算。 */
public final class GearGiantAnim {
    public static final int NONE = 0;
    /** 近身砸击：双臂举过头顶蓄力。 */
    public static final int MELEE_WINDUP = 1;
    /** 近身砸击：双臂猛挥落下。 */
    public static final int MELEE_STRIKE = 2;
    public static final int CHARGE_WINDUP = 3;
    public static final int CHARGE_RUSH = 4;
    /** 旋风横扫：整机自转。 */
    public static final int SPIN = 8;
    public static final int BARRAGE = 9;
    public static final int STEAM = 10;
    public static final int BEAM_WARM = 11;
    public static final int BEAM_FIRE = 12;
    /** 踩踏：抬腿跺地，触发地裂齿轮。 */
    public static final int STOMP = 14;
    /** 机械钩爪：右臂前探锁定目标（蓄力）。 */
    public static final int HOOK_WINDUP = 15;
    /** 机械钩爪：掷出爪头的甩臂瞬间。 */
    public static final int HOOK_THROW = 16;
    /** 机械钩爪：爪头命中玩家后，巨人双手收链拖拽。 */
    public static final int HOOK_PULL = 17;
    /** 近身连招第二段：横摆背抽。 */
    public static final int MELEE_SWEEP = 18;

    public static final int TRACTION = 19, POUND = 20, SHEAR_LEFT = 21, SHEAR_RIGHT = 22;

    public record Frame(int pose, float elapsed, float length) {
        public float progress() { return Mth.clamp(elapsed / length, 0, 1); }
    }

    public static Frame sample(GearGiantEntity entity, float partial) {
        GearAttack plan = entity.plan();
        float t = plan.elapsed(entity.level().getGameTime()) + partial;
        int hit = plan.move().impact;
        if (entity.isHookReeling()) return new Frame(HOOK_PULL, t - hit, 40);
        return switch (plan.move()) {
            case SLAM -> t < hit - 5 ? new Frame(MELEE_WINDUP, t, hit - 5)
                    : t < hit + 5 ? new Frame(MELEE_STRIKE, t - hit + 5, 10)
                    : new Frame(MELEE_SWEEP, t - hit - 5, 24);
            case RUSH -> t < hit ? new Frame(CHARGE_WINDUP, t, hit)
                    : new Frame(CHARGE_RUSH, t - hit, plan.move().duration - hit);
            case SALVO -> new Frame(BARRAGE, t, plan.move().duration);
            case HOOK -> t < hit - 5 ? new Frame(HOOK_WINDUP, t, hit - 5) : new Frame(HOOK_THROW, t - hit + 5, 10);
            case TRACTION -> t < GearAttack.RELEASE ? new Frame(TRACTION, t, GearAttack.RELEASE)
                    : new Frame(POUND, t - GearAttack.CRUSH, 12);
            case TREMOR -> new Frame(POUND, t - hit - (t < hit + 11 ? 0 : GearAttack.WAVE_GAP), 12);
            case SHEAR -> t < hit + 11 ? new Frame(SHEAR_LEFT, t - hit, hit)
                    : new Frame(SHEAR_RIGHT, t - GearAttack.SHEAR_SHIFT, GearAttack.SHEAR_SHIFT - hit);
            case PRESS -> new Frame(POUND, t - (t < hit + 11 ? hit : GearAttack.REVERSAL), 12);
            case VENTS -> new Frame(STOMP, t, 55);
            case BEAM -> t < hit ? new Frame(BEAM_WARM, t, hit) : new Frame(BEAM_FIRE, t - hit, GearAttack.BEAM_TICKS);
            case FINALE -> t < hit ? new Frame(STEAM, t, hit)
                    : t < GearAttack.ARMS_END ? new Frame(SPIN, t - hit, GearAttack.ARMS_END - hit)
                    : new Frame(POUND, t - GearAttack.FINISH, 12);
            default -> new Frame(NONE, 0, 1);
        };
    }

    /** 平滑收尾（开始快、结尾慢）。 */
    public static float easeOut(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - c) * (1.0F - c);
    }

    /** 平滑起落（两端慢、中间快）。 */
    public static float easeInOut(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    /** 单峰脉冲：0→1→0，pow 控制峰值出现的早晚（<1 提前到达峰值）。 */
    public static float pulse(float t, float pow) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return Mth.sin((float) Math.pow(c, pow) * Mth.PI);
    }

    private GearGiantAnim() {
    }
}
