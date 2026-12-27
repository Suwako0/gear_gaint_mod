package cn.blockforge.generated.geargiant1211ngear.client.fx;

import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static cn.blockforge.generated.geargiant1211ngear.entity.GearAttack.*;
import static net.minecraft.client.renderer.RenderStateShard.*;

/** World-space, unlit quad effects. The pose stack is already relative to the rendered entity. */
public final class FoundryFx {
    private static final RenderType FOUNDRY = RenderType.create("gear_giant_foundry",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 32768, false, true,
            RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).createCompositeState(false));
    private static final int HOT = 0xff5628, GOLD = 0xffb23c, WHITE = 0xfff6c7, COOL = 0x4fffda;
    private static final double TAU = Math.PI * 2;
    private static final int[] SIDES = {-1, 1};
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private final Matrix4f pose;
    private final VertexConsumer buffer;
    private final Vec3 anchor;
    private final float age;

    public FoundryFx(Entity entity, float partial, PoseStack stack, MultiBufferSource buffers) {
        this(stack, buffers, entity.getPosition(partial), entity.tickCount + partial);
    }

    private FoundryFx(PoseStack stack, MultiBufferSource buffers, Vec3 anchor, float age) {
        this.pose = stack.last().pose();
        this.buffer = buffers.getBuffer(FOUNDRY);
        this.anchor = anchor;
        this.age = age;
    }

    /** The charging block state is already synced by Create. No particle or per-frame network traffic. */
    public static void charge(PoseStack stack, MultiBufferSource buffers, long tick, float partial) {
        float age = tick % 1200 + partial;
        FoundryFx fx = new FoundryFx(stack, buffers, Vec3.ZERO, age);
        Vec3 top = new Vec3(0.5, 1.02, 0.5);
        fx.dial(top, 0.61, age * TAU / 80, GOLD);
        fx.column(top, 0.18, 1.8, COOL, 230);
        for (int i = 0; i < 3; i++) {
            double t = (age / 40 + i / 3.0) % 1;
            double radius = 0.48 - 0.3 * t;
            fx.arc(top.add(0, t * 1.4, 0), radius - 0.04, radius, 0, TAU, COOL, (int) (230 * (1 - t)));
        }
    }

    public void boss(GearGiantEntity boss, float partial) {
        Vec3 base = anchor.add(0, 0.08, 0);
        if (!boss.isAlive()) {
            double t = (boss.deathTime + partial) / 20.0;
            burst(base, 8, t);
            burst(base.add(0, 1.5, 0), 4, t);
            return;
        }
        if (boss.isPhaseInvulnerable() || boss.isWaking()) {
            int tint = boss.isWaking() ? COOL : WHITE;
            for (int i = 0; i < 3; i++) {
                double p = (age / 32 + i / 3.0) % 1;
                dial(base.add(0, 4.3 * p, 0), 1.9 + 0.7 * Math.sin(p * Math.PI), age * 0.075 * (i == 1 ? -1 : 1), tint);
            }
            for (int i = 0; i < 12; i++) {
                Vec3 at = base.add(polar(i * TAU / 12 + age * 0.025, 2));
                column(at, 0.22, 4 + Math.sin(age * 0.24 + i), tint, 130);
            }
            return;
        }
        if (boss.isStaggered()) {
            dial(base, 2.1, -age * 0.018, COOL);
            for (int i = 0; i < 4; i++) {
                double a = i * TAU / 4 + age * 0.02;
                Vec3 tip = base.add(polar(a, 1.65 + Math.cos(age * 0.26) * 0.18));
                for (int s : SIDES) strip(tip, tip.add(polar(a + s * 0.6, 0.55)), 0.055, COOL, 230);
            }
            return;
        }
        if (boss.isShieldActive()) {
            for (int i = 0; i < 3; i++) {
                double angle = age * 0.045 + i * TAU / 3;
                wall(base, 2.1, 2.95, angle, 1.7, COOL, 48);
                arc(base.add(0, 2.95, 0), 2.06, 2.14, angle, 1.7, COOL, 210);
            }
        }
        GearAttack a = boss.plan();
        if (a.move() == Move.IDLE) return;
        double time = a.elapsed(boss.level().getGameTime()) + partial;
        double impact = a.move().impact;
        Vec3 center = a.origin().add(0, 0.085, 0);
        Vec3 aim = a.aim().add(0, 0.085, 0);
        switch (a.move()) {
            case SLAM -> {
                zone(aim, 0, SLAM_RADIUS, time, impact);
                if (time >= impact) zone(center, 0, SWEEP_RADIUS, time - impact, SWEEP - impact);
                if (time >= SWEEP && time < SWEEP + 7)
                    wall(center, SWEEP_RADIUS, 0.58, time * 0.5, TAU, GOLD, 155);
            }
            case PRESS -> {
                zone(center, 0, PRESS_RADIUS, time, impact);
                if (time >= impact) zone(center, PRESS_RADIUS, OUTER_RADIUS, time - impact, REVERSAL - impact);
            }
            case RUSH -> {
                if (time <= impact + 15) {
                    Vec3 from = time < impact ? center : base;
                    rail(from, aim, RUSH_WIDTH, time >= impact);
                    for (int i = 0; i < 7; i++) {
                        Vec3 tip = from.lerp(aim, (i + age * 0.08 % 1) / 7);
                        for (int s : SIDES)
                            strip(tip, tip.subtract(a.direction().yRot(s * 0.72F)), 0.055, GOLD, 210);
                    }
                }
            }
            case VENTS -> {
                for (int i = 0; i < 7; i++) {
                    double dt = time - ventTick(i);
                    if (dt < -26 || dt >= 11) continue;
                    Vec3 at = a.vent(i).add(0, 0.09, 0);
                    zone(at, 0, VENT_RADIUS, 26 + dt, 26);
                    if (dt >= 0) {
                        wall(at, 1.55, 4 * Math.sin(Math.PI * dt / 11), dt, TAU, HOT, 160);
                        column(at, 0.75, 4.2 * (1 - dt / 11), WHITE, 240);
                    }
                }
            }
            case BEAM, HOOK -> {
                boolean laser = a.move() == Move.BEAM;
                boolean burning = time >= impact;
                if (burning && (!laser || time >= impact + 24)) return;
                Vec3 end = boss.level().clip(new ClipContext(a.muzzle(), a.aim(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, boss)).getLocation();
                double width = laser ? BEAM_RADIUS : 0.12;
                Vec3 start = a.muzzle();
                Vec3 axis = end.subtract(start).normalize();
                Vec3 right = perpendicular(axis).scale(width);
                if (laser) {
                    beam(start.add(right), end.add(right), 0.025, GOLD, 205);
                    beam(start.subtract(right), end.subtract(right), 0.025, GOLD, 205);
                }
                beam(start, end, burning ? width : 0.05, HOT, burning ? 112 : 190);
                beam(start, end, burning ? 0.26 : 0.016, WHITE, 255);
                if (laser) {
                    rotor(start.add(axis.scale(1.4)), axis, age * 0.18, burning ? 1.2 : 1.4 - time / impact);
                    if (burning) {
                        // Concentric drive rings run down the shaft, stopping at the first solid block.
                        for (double d = 2 + (time - impact) * 0.65 % 5; d < start.distanceTo(end); d += 5)
                            rotor(start.add(axis.scale(d)), axis, -age * 0.27, 0.73);
                        column(end, 0.65, 2.8, GOLD, 210);
                    }
                } else {
                    dial(start, 1.4 - time / impact, age * 0.18, GOLD);
                }
            }
            case SALVO -> {
                if (time < impact) {
                    for (int i = -2; i <= 2; i++) {
                        Vec3 delta = a.aim().subtract(a.muzzle()).normalize().yRot(i * 0.23F);
                        beam(a.muzzle(), a.muzzle().add(delta.scale(5)), 0.04, GOLD, 180);
                    }
                }
            }
            case FINALE -> {
                if (time <= ARMS_END) {
                    dial(center, HUB, -time * 0.045, COOL);
                    dial(center, REACH, time * 0.033, GOLD);
                    boolean firing = time >= impact;
                    for (int i = 0; i < 4; i++) {
                        Vec3 dir = a.arm(i, time);
                        Vec3 from = center.add(dir.scale(HUB)), to = center.add(dir.scale(REACH));
                        rail(from, to, ARM_WIDTH, firing);
                        if (firing) {
                            // Teeth travel around the two bearings at the ends of each live shaft.
                            Vec3 h = UP.scale(1.15);
                            rotor(from.add(h), dir, -age * 0.24, 0.82);
                            rotor(to.add(h), dir, age * 0.18, 1.25);
                            beam(from.add(h), to.add(h), 0.34, HOT, 185);
                            beam(from.add(h), to.add(h), 0.1, WHITE, 255);
                            column(to, 0.5, 2.5, GOLD, 245);
                        } else {
                            double start = Math.atan2(dir.z, dir.x);
                            arc(center, 10.9, 11.1, start, time / impact * 1.48, GOLD, 165);
                        }
                    }
                }
                if (time >= ARMS_END) zone(center, 0, PRESS_RADIUS, time - ARMS_END, FINISH - ARMS_END);
            }
            default -> {}
        }
    }

    private static Vec3 perpendicular(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > 0.98 ? new Vec3(1, 0, 0) : UP).normalize();
    }

    private void rotor(Vec3 center, Vec3 axis, double angle, double r) {
        Vec3 side = perpendicular(axis);
        Vec3 vertical = side.cross(axis);
        Vec3 previous = side.scale(Math.cos(angle)).add(vertical.scale(Math.sin(angle)));
        for (int i = 1; i <= 24; i++) {
            double a = angle + TAU * i / 24;
            Vec3 next = side.scale(Math.cos(a)).add(vertical.scale(Math.sin(a)));
            double radius = i % 3 == 0 ? r : 0.81 * r;
            vertex(center.add(previous.scale(0.60 * r)), GOLD, 185);
            vertex(center.add(previous.scale(radius)), WHITE, 245);
            vertex(center.add(next.scale(radius)), WHITE, 245);
            vertex(center.add(next.scale(0.60 * r)), GOLD, 185);
            if (i % 6 == 0) {
                ribbon(center, center.add(next.scale(0.60 * r)), next.cross(axis).scale(0.065), GOLD, 230);
            }
            previous = next;
        }
    }

    public void link(Vec3 from, Vec3 to, boolean chain) {
        Vec3 axis = to.subtract(from).normalize();
        beam(from, to, chain ? 0.046 : 0.024, chain ? 0x403544 : COOL, 210);
        int n = Math.min(64, 1 + (int) (from.distanceTo(to) * (chain ? 2.5 : 0.8)));
        for (int i = 0; i < n; i++) {
            Vec3 start = from.lerp(to, (i + age * (chain ? 0.08 : 0.15) % 1) / n);
            beam(start, start.add(axis.scale(chain ? 0.18 : 0.36)), chain ? 0.075 : 0.055,
                    chain ? GOLD : WHITE, 245);
        }
    }

    private void zone(Vec3 p, double inside, double outside, double time, double hit) {
        double progress = Math.min(time / hit, 1);
        if (time < 0 || time > hit + 10) return;
        if (time >= hit) {
            double fade = 1 - (time - hit) / 10;
            wall(p, outside, 1.35 * fade, 0, TAU, HOT, (int) (fade * 210));
            if (inside > 0) wall(p, inside, fade, 0, TAU, GOLD, (int) (fade * 215));
            arc(p, inside, outside, 0, TAU, GOLD, (int) (fade * 100));
            burst(p, outside, 1 - fade);
            return;
        }
        int glow = (int) (140 + 105 * progress);
        arc(p, inside, outside, 0, TAU, HOT, (int) (28 + 48 * progress));
        if (inside > 0) arc(p, inside, inside + 0.12, 0, TAU, WHITE, glow);
        dial(p, outside, age * 0.022, HOT);
        double fill = inside + (outside - inside) * progress;
        arc(p.add(0, 0.02, 0), Math.max(inside, fill - 0.14), fill, 0, TAU, WHITE, glow);
        wall(p, outside, 0.15 + 0.35 * progress, 0, TAU, GOLD, glow / 2);
    }

    private void burst(Vec3 p, double radius, double t) {
        if (t < 0 || t >= 1) return;
        double reach = radius * Math.sqrt(t);
        int alpha = (int) (255 * (1 - t));
        arc(p.add(0, 0.12, 0), Math.max(0, reach - 0.25), reach, 0, TAU, WHITE, alpha);
        for (int i = 0; i < 16; i++) {
            Vec3 at = p.add(polar(i * TAU / 16, reach * (0.65 + 0.3 * (i % 2))));
            column(at, 0.11, (1 - t) * (1 + i % 3), i % 2 == 0 ? GOLD : WHITE, alpha);
        }
    }

    private void dial(Vec3 at, double radius, double phase, int color) {
        double w = Math.min(0.18, radius / 10);
        arc(at, radius - w, radius, 0, TAU, color, 225);
        int teeth = radius >= 4 ? 24 : 12;
        for (int i = 0; i < teeth; i++) {
            double angle = phase + i * TAU / teeth;
            double length = i % 3 == 0 ? w * 3.6 : w * 2;
            strip(at.add(polar(angle, radius - w)), at.add(polar(angle, radius - length)),
                    w * 0.65, i % 3 == 0 ? WHITE : color, 230);
        }
    }

    private void rail(Vec3 a, Vec3 b, double width, boolean active) {
        Vec3 edge = b.subtract(a).cross(UP).normalize().scale(width);
        strip(a, b, width, HOT, active ? 120 : 58);
        strip(a.add(edge), b.add(edge), 0.06, active ? WHITE : GOLD, 230);
        strip(a.subtract(edge), b.subtract(edge), 0.06, active ? WHITE : GOLD, 230);
    }

    private void strip(Vec3 a, Vec3 b, double width, int color, int alpha) {
        ribbon(a, b, b.subtract(a).cross(UP).normalize().scale(width), color, alpha);
    }

    private void beam(Vec3 a, Vec3 b, double width, int color, int alpha) {
        Vec3 axis = b.subtract(a).normalize();
        Vec3 right = perpendicular(axis);
        ribbon(a, b, right.scale(width), color, alpha);
        ribbon(a, b, axis.cross(right).scale(width), color, alpha);
    }

    private void ribbon(Vec3 a, Vec3 b, Vec3 edge, int color, int alpha) {
        vertex(a.add(edge), color, alpha);
        vertex(a.subtract(edge), color, alpha);
        vertex(b.subtract(edge), color, alpha);
        vertex(b.add(edge), color, alpha);
    }

    private void column(Vec3 p, double width, double height, int color, int alpha) {
        Vec3 edge = polar(age * 0.07, width);
        for (int i = 0; i < 2; i++) {
            vertex(p.add(edge), color, alpha);
            vertex(p.subtract(edge), color, alpha);
            vertex(p.subtract(edge).add(0, height, 0), color, 0);
            vertex(p.add(edge).add(0, height, 0), color, 0);
            edge = new Vec3(-edge.z, 0, edge.x);
        }
    }

    private void arc(Vec3 p, double r1, double r2, double start, double span, int tint, int alpha) {
        int steps = (int) Math.ceil(span * (r2 > 4 ? 10 : 5));
        Vec3 last = polar(start, 1);
        for (int i = 1; i <= steps; i++) {
            Vec3 next = polar(start + span * i / steps, 1);
            vertex(p.add(last.scale(r1)), tint, alpha);
            vertex(p.add(last.scale(r2)), tint, alpha);
            vertex(p.add(next.scale(r2)), tint, alpha);
            vertex(p.add(next.scale(r1)), tint, alpha);
            last = next;
        }
    }

    private void wall(Vec3 p, double r, double height, double start, double span, int tint, int alpha) {
        int steps = (int) Math.ceil(span * (r > 4 ? 10 : 5));
        Vec3 last = p.add(polar(start, r));
        for (int i = 1; i <= steps; i++) {
            Vec3 next = p.add(polar(start + span * i / steps, r));
            vertex(last, tint, alpha);
            vertex(next, tint, alpha);
            vertex(next.add(0, height, 0), tint, 0);
            vertex(last.add(0, height, 0), tint, 0);
            last = next;
        }
    }

    private static Vec3 polar(double angle, double radius) {
        return new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private void vertex(Vec3 p, int color, int alpha) {
        buffer.addVertex(pose, (float) (p.x - anchor.x), (float) (p.y - anchor.y), (float) (p.z - anchor.z))
                .setColor(color | (alpha << 24));
    }
}
