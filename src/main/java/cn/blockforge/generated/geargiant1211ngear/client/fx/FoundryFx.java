package cn.blockforge.generated.geargiant1211ngear.client.fx;

import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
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
            GearAttack shot = boss.relay();
            if (shot.move() == Move.RELAY) relay(shot, shot.elapsed(boss.level().getGameTime()) + partial);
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
            case TRACTION -> traction(center, time);
            case TREMOR -> tremor(center, time);
            case SHEAR -> shear(a, time);
            case SLAM -> {
                zone(aim, 0, SLAM_RADIUS, time, impact);
                if (time >= impact) zone(center, 0, SWEEP_RADIUS, time - impact, SWEEP - impact);
                if (time >= SWEEP && time < SWEEP + 7) {
                    wall(center, SWEEP_RADIUS, 0.58, time * 0.5, TAU, GOLD, 155);
                    arc(center.add(0, 0.54, 0), 2.1, SWEEP_RADIUS, time * 0.85, 2.35, WHITE, 165);
                }
            }
            case PRESS -> {
                zone(center, 0, PRESS_RADIUS, time, impact);
                if (time >= impact) zone(center, PRESS_RADIUS, OUTER_RADIUS, time - impact, REVERSAL - impact);
            }
            case RUSH -> rush(a, base, center, aim, time - impact);
            case VENTS -> {
                for (int i = 0; i < 7; i++) {
                    double dt = time - ventTick(i);
                    if (dt < -impact || dt >= 11) continue;
                    Vec3 at = a.vent(i).add(0, 0.09, 0);
                    zone(at, 0, VENT_RADIUS, impact + dt, impact);
                    if (dt >= 0) {
                        wall(at, 1.55, 4 * Math.sin(Math.PI * dt / 11), dt, TAU, HOT, 160);
                        column(at, 0.75, 4.2 * (1 - dt / 11), WHITE, 240);
                    }
                }
            }
            case BEAM, HOOK -> {
                boolean laser = a.move() == Move.BEAM;
                boolean burning = time >= impact;
                if (burning && (!laser || time >= impact + BEAM_TICKS)) return;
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
            case SALVO -> salvo(boss, a, time);
            case FINALE -> {
                if (time < ARMS_END) {
                    boolean overload = time >= HUB_PULSE - 28 && time < HUB_PULSE + 10;
                    dial(center, HUB, -time * 0.045, overload ? HOT : COOL);
                    if (overload) zone(center, 0, PULSE_RADIUS, time - HUB_PULSE + 28, 28);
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
                            double roll = (time - impact) / 16;
                            for (int k = 0; k < 3; k++) {
                                Vec3 spark = from.lerp(to, (roll + k / 3.0) % 1);
                                column(spark, 0.16, 2.6, GOLD, 245);
                            }
                            beam(from.add(h), to.add(h), 0.4 + 0.06 * Math.cos(age), HOT, 195);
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

    public void flyingGear(GearProjectileEntity gear) {
        Vec3 axis = gear.getDeltaMovement().normalize();
        if (axis.lengthSqr() < 0.5) return;
        boolean heavy = gear.isOvercharged();
        Vec3 side = perpendicular(axis);
        Vec3 up = side.cross(axis);
        double r = heavy ? 0.59 : 0.45;
        double length = Math.min(age * 1.25, heavy ? 4.6 : 3.1);
        Vec3 tail = anchor.subtract(axis.scale(length));
        int tint = heavy ? HOT : GOLD;
        ribbon(anchor, tail, side.scale(0.055), tint, 185);
        ribbon(anchor, tail, up.scale(0.055), WHITE, 145);
        for (int s : SIDES) {
            double spin = age * 0.32;
            Vec3 last = anchor.add(side.scale(Math.cos(spin) * r * s)).add(up.scale(Math.sin(spin) * r * s));
            for (int i = 1; i <= 6; i++) {
                double p = i / 6.0;
                double angle = p * 3.8 + spin;
                Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 next = anchor.lerp(tail, p).add(radial.scale(s * r * (1 - p * 0.8)));
                ribbon(last, next, radial.cross(axis).scale(0.1 * (1.1 - p)), tint, (int) (245 * (1.1 - p)));
                last = next;
            }
        }
        if (heavy) rotor(anchor.subtract(axis.scale(0.12)), axis, age * 0.34, 0.74);
    }

    private void salvo(GearGiantEntity boss, GearAttack a, double t) {
        int wave = salvoWave(t);
        boolean crown = wave == 2;
        if (crown) {
            Vec3 mark = a.aim().add(0, -0.92, 0);
            int lock = volleyTick(1) + SALVO_RECOVER;
            if (clear(boss, a.muzzle(), a.aim())) {
                zone(mark, 0, BLAST_RADIUS, t - lock, SALVO_BLAST - lock);
                if (t >= SALVO_BLAST && t < SALVO_BLAST + 9)
                    column(mark, 1.12, 6 * (1 - (t - SALVO_BLAST) / 9), WHITE, 245);
            }
        }
        Vec3 forward = a.direction();
        for (int i = -spread(wave); i <= spread(wave); i++) {
            double dt = t - fireTick(wave, i);
            if (dt > 5) continue;
            double charge = Math.clamp(1 + dt / 16, 0, 1);
            Vec3 from = a.port(wave, i);
            if (!clear(boss, a.muzzle(), from)) continue;
            Vec3 dir = a.shotDirection(wave, i);
            if (crown || i == 0) {
                double radius = (crown ? 0.59 : 1.1) * (0.35 + charge * 0.65);
                rotor(from, forward, (wave == 1 ? -1 : 1) * age * 0.23, radius);
                if (crown) beam(a.muzzle(), from, 0.026, GOLD, 180);
            }
            if (dt < 0) {
                Vec3 end = from.add(dir.scale(Math.min(from.distanceTo(a.aim()), 10) * (0.45 + charge * 0.55)));
                beam(from, end, 0.032, crown ? HOT : GOLD, (int) (65 + 130 * charge));
                Vec3 spark = from.lerp(end, (age / 9) % 1);
                beam(spark, spark.add(dir.scale(0.38)), 0.065, WHITE, 225);
            } else {
                double flash = 1 - dt / 5;
                beam(from, from.add(dir.scale(2 * flash)), 0.18 * flash, WHITE, (int) (240 * flash));
            }
        }
    }

    private static boolean clear(GearGiantEntity boss, Vec3 from, Vec3 to) {
        return boss.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, boss)).getLocation().distanceToSqr(to) < 0.001;
    }

    private void relay(GearAttack shot, double t) {
        Vec3 emitter = anchor.add(0, 4.65, 0);
        Vec3 mark = shot.aim().add(0, 0.08, 0);
        double dt = t - Move.RELAY.impact;
        zone(mark, 0, RELAY_RADIUS, t, Move.RELAY.impact);
        if (dt >= 10) return;
        double flash = dt < 0 ? 0 : 1 - dt / 10;
        Vec3 axis = mark.subtract(emitter).normalize();
        rotor(emitter, axis, -age * 0.21, 1.12);
        Vec3 top = mark.add(0, 5, 0);
        beam(emitter, top, 0.04 + 0.24 * flash, COOL, 185);
        beam(top, mark, 0.045 + 0.65 * flash, COOL, 205);
        dial(top, 1.18, age * 0.15, COOL);
        if (dt < 0) {
            Vec3 packet = emitter.lerp(top, (age / 12) % 1);
            beam(packet, packet.add(top.subtract(emitter).normalize().scale(0.8)), 0.14, WHITE, 245);
            dial(mark.add(0, -dt / Move.RELAY.impact * 4, 0), 1.15, -age * 0.18, COOL);
        } else {
            beam(top, mark, 0.2 * flash, WHITE, 250);
            column(mark, 1.4 * flash, 7, COOL, 235);
        }
    }

    private void rush(GearAttack plan, Vec3 base, Vec3 start, Vec3 end, double elapsed) {
        Vec3 forward = plan.direction();
        Vec3 side = forward.cross(UP);
        if (elapsed < RUSH_TICKS) {
            Vec3 from = elapsed < 0 ? start : base;
            double remaining = end.subtract(from).dot(forward);
            if (remaining > 0) rail(from, end, RUSH_WIDTH, elapsed >= 0);
            // Keep arrow spacing fixed as the danger lane shortens.
            double windup = 1 + Math.min(0, elapsed) / Move.RUSH.impact;
            double offset = (windup * windup * 8 + Math.max(0, elapsed) * 0.5) % 2.5;
            for (double d = 1 + offset; d < remaining; d += 2.5) {
                Vec3 tip = from.add(forward.scale(d));
                Vec3 tail = tip.subtract(forward.scale(0.85));
                for (int s : SIDES)
                    strip(tip, tail.add(side.scale(s * 0.72)), 0.07, elapsed < -6 ? GOLD : WHITE, 220);
            }
            if (elapsed < 0) {
                double r = 2.5 - windup * 1.55;
                for (int s : SIDES)
                    arc(start, r, r + 0.11, windup * TAU + s * Math.PI / 2, 2.45, GOLD, 210);
                return;
            }
        }

        burst(start, 2.6, elapsed / 6);
        double brake = Math.clamp((elapsed - RUSH_TICKS) / RUSH_BRAKE_TICKS, 0, 1);
        double length = Math.min(5, start.distanceTo(base)) * (1 - brake);
        for (int s : SIDES) {
            Vec3 foot = base.add(side.scale(s * 0.66));
            Vec3 shoulder = base.add(side.scale(s * 1.28)).add(0, 2.24, 0);
            Vec3 wake = forward.scale(-length);
            trail(foot, foot.add(wake), side.scale(0.16), GOLD, HOT);
            trail(shoulder, shoulder.add(wake).add(0, 0.32, 0), UP.scale(0.18), WHITE, GOLD);
            for (int i = 0; i < 4; i++) {
                double p = (elapsed * 0.23 + i * 0.25) % 1;
                Vec3 spark = foot.add(wake.scale(p)).add(side.scale(s * p * (0.6 + 0.2 * i)))
                        .add(0, (0.28 + i * 0.12) * 4 * p * (1 - p), 0);
                beam(spark, spark.add(wake.scale(0.09)), 0.028, i % 2 == 0 ? WHITE : GOLD,
                        (int) (255 * (1 - p) * (1 - brake)));
            }
        }
        if (brake > 0) {
            double r = 0.8 + brake * 1.6;
            arc(base, r - 0.14, r, 0, TAU, GOLD, (int) (220 * (1 - brake)));
        }
    }

    private void trail(Vec3 front, Vec3 back, Vec3 edge, int hot, int cool) {
        vertex(front.add(edge), hot, 225);
        vertex(front.subtract(edge), hot, 225);
        vertex(back.subtract(edge.scale(0.15)), cool, 0);
        vertex(back.add(edge.scale(0.15)), cool, 0);
    }

    private void traction(Vec3 center, double t) {
        double start = Move.TRACTION.impact;
        if (t >= RELEASE) {
            zone(center, 0, PRESS_RADIUS, t - RELEASE, CRUSH - RELEASE);
            return;
        }
        boolean pulling = t >= start;
        double force = pulling ? 1 : t / start;
        dial(center, PULL_RADIUS, -age * 0.024, GOLD);
        dial(center, 2.5, age * 0.125, COOL);
        wall(center, PULL_RADIUS, 0.8, 0, TAU, GOLD, 120);
        // Repeating chevrons accelerate toward the intake. The raised trails show the direction up close.
        for (int i = 0; i < 12; i++) {
            double angle = i * TAU / 12 + age * 0.014;
            for (int j = 0; j < 3; j++) {
                double p = (j / 3.0 + (pulling ? (t - start) / 22 : t / 48 + 0.5)) % 1;
                double r = PULL_RADIUS - p * (PULL_RADIUS - 2.5);
                Vec3 tip = center.add(polar(angle, r));
                int alpha = (int) (230 * Math.sin(Math.PI * p));
                for (int s : SIDES)
                    strip(tip, tip.add(polar(angle + 0.58 * s, 1.0)), 0.095, GOLD, alpha);
                if (pulling) {
                    Vec3 front = tip.add(0, 0.2 + p * p * 1.9, 0);
                    Vec3 tail = center.add(polar(angle - 0.11, r + 1.7)).add(0, 0.15 + p * p * 1.45, 0);
                    beam(front, tail, 0.055, COOL, alpha);
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            double p = (age / 18 + i / 3.0) % 1;
            double r = 2.5 + (1 - p) * 2.5;
            arc(center.add(0, p * 2.2 * force, 0), r - 0.1, r, 0, TAU, COOL, (int) (170 * force));
        }
    }

    private void tremor(Vec3 center, double t) {
        for (int i = 0; i < 2; i++) {
            double dt = t - Move.TREMOR.impact - i * WAVE_GAP;
            if (dt < -22 || dt > WAVE_LENGTH) continue;
            if (dt < 0) {
                dial(center, 1.5 - dt * 0.16, age * 0.1, GOLD);
                continue;
            }
            double r = waveRadius(dt);
            arc(center, r - WAVE_WIDTH, r + WAVE_WIDTH, 0, TAU, HOT, 130);
            wall(center, r, 0.74, 0, TAU, GOLD, 235);
            dial(center.add(0, 0.3, 0), r, dt * 0.025, WHITE);
            for (int k = 0; k < 32; k++)
                column(center.add(polar(k * TAU / 32, r)), 0.15, 0.7, WHITE, 220);
        }
    }

    private void shear(GearAttack a, double t) {
        for (int pass = 0; pass < 2; pass++) {
            double dt = shearTime(pass, t);
            if (dt < -shearWindup(pass) || dt >= 10) continue;
            for (int i = firstLane(pass); i <= 3; i += 2) {
                Vec3 from = a.lane(i, -9).add(0, 0.09, 0);
                Vec3 to = a.lane(i, 9).add(0, 0.09, 0);
                if (dt < 0) {
                    rail(from, to, LANE_WIDTH, false);
                    double h = bladeHeight(dt);
                    beam(from.add(0, h, 0), to.add(0, h, 0), 0.044, GOLD, 195);
                    for (int s : SIDES)
                        rotor(a.lane(i, s * 9).add(0, h + 0.55, 0), a.direction(), age * 0.15, 0.74);
                } else {
                    double fade = 1 - dt / 10;
                    Vec3 mid = from.lerp(to, 0.5);
                    strip(from, to, LANE_WIDTH, HOT, (int) (190 * fade));
                    ribbon(from.add(0, 1.5, 0), to.add(0, 1.5, 0), UP.scale(1.5), GOLD, (int) (150 * fade));
                    beam(from, to, 0.24 * fade, WHITE, 250);
                    for (int k = -4; k <= 4; k++)
                        column(mid.add(a.direction().scale(k * 2)), 0.25, fade * (2 + k % 2), WHITE, 235);
                }
            }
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
