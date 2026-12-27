package cn.blockforge.generated.geargiant1211ngear.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Immutable, server-authored attack snapshot. Coordinates stay locked even if the target moves. */
public record GearAttack(Move move, long start, Vec3 origin, Vec3 aim) {
    public enum Move {
        IDLE(0, 0), SLAM(24, 53), RUSH(28, 48), SALVO(18, 54), HOOK(24, 44),
        PRESS(30, 75), VENTS(26, 76), BEAM(34, 70), FINALE(42, 130);

        public final int impact;
        public final int duration;

        Move(int impact, int duration) {
            this.impact = impact;
            this.duration = duration;
        }
    }

    public static final GearAttack IDLE = new GearAttack(Move.IDLE, 0, Vec3.ZERO, Vec3.ZERO);
    public static final double SLAM_RADIUS = 3.2, SWEEP_RADIUS = 5.5, RUSH_WIDTH = 1.8;
    public static final double PRESS_RADIUS = 6, OUTER_RADIUS = 13, VENT_RADIUS = 2.1;
    public static final double BEAM_RADIUS = 0.95, ARM_WIDTH = 0.85, HUB = 3, REACH = 15;
    public static final int SWEEP = 42, REVERSAL = 60, ARMS_END = 90, FINISH = 116;

    public int elapsed(long gameTime) {
        return (int) Math.max(0, gameTime - start);
    }

    public Vec3 direction() {
        return aim.subtract(origin).multiply(1, 0, 1).normalize();
    }

    public Vec3 muzzle() {
        return origin.add(0, 2.95, 0);
    }

    public Vec3 vent(int index) {
        if (index == 0) return aim;
        double angle = (index - 1) * Math.PI / 3;
        return aim.add(Math.cos(angle) * 4.5, 0, Math.sin(angle) * 4.5);
    }

    public static int ventTick(int index) {
        return Move.VENTS.impact + index * 6;
    }

    /** Sweeps a quarter turn. The central bearing is safe until the finishing blow. */
    public Vec3 arm(int index, double time) {
        Vec3 forward = direction();
        double t = Math.clamp((time - Move.FINALE.impact) / (ARMS_END - Move.FINALE.impact), 0, 1);
        double a = Math.atan2(forward.z, forward.x) + (index + t) * Math.PI / 2;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    public static double distanceToLine(Vec3 pos, Vec3 from, Vec3 to) {
        Vec3 line = to.subtract(from);
        double fraction = Math.clamp(pos.subtract(from).dot(line) / Math.max(1e-8, line.lengthSqr()), 0, 1);
        return pos.distanceTo(from.add(line.scale(fraction)));
    }

    public CompoundTag encode() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Move", move.name());
        tag.putLong("Start", start);
        tag.putDouble("X", origin.x);
        tag.putDouble("Y", origin.y);
        tag.putDouble("Z", origin.z);
        tag.putDouble("AimX", aim.x);
        tag.putDouble("AimY", aim.y);
        tag.putDouble("AimZ", aim.z);
        return tag;
    }

    public static GearAttack decode(CompoundTag tag) {
        if (tag.isEmpty()) return IDLE;
        return new GearAttack(Move.valueOf(tag.getString("Move")), tag.getLong("Start"),
                new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                new Vec3(tag.getDouble("AimX"), tag.getDouble("AimY"), tag.getDouble("AimZ")));
    }
}
