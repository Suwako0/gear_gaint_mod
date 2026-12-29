package cn.blockforge.generated.geargiant1211ngear.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Immutable, server-authored attack snapshot. Coordinates stay locked even if the target moves. */
public record GearAttack(Move move, long start, Vec3 origin, Vec3 aim) {
    public enum Move {
        IDLE(0, 0), SLAM(24, 53), RUSH(28, 48), SALVO(22, 110), RELAY(30, 42), HOOK(24, 44),
        PRESS(26, 68), VENTS(24, 72), BEAM(30, 80), FINALE(42, 244),
        TRACTION(24, 96), TREMOR(22, 90), SHEAR(28, 68);

        public final int impact;
        public final int duration;

        Move(int impact, int duration) {
            this.impact = impact;
            this.duration = duration;
        }
    }

    public static final GearAttack IDLE = new GearAttack(Move.IDLE, 0, Vec3.ZERO, Vec3.ZERO);
    public static final double SLAM_RADIUS = 3.8, SWEEP_RADIUS = 6.5, RUSH_WIDTH = 2.1;
    public static final int RUSH_TICKS = 15;
    public static final int RUSH_BRAKE_TICKS = Move.RUSH.duration - Move.RUSH.impact - RUSH_TICKS;
    public static final double RUSH_SPEED = 1.2;
    public static final double PRESS_RADIUS = 6, OUTER_RADIUS = 15, VENT_RADIUS = 2.6;
    public static final double BEAM_RADIUS = 1.2, ARM_WIDTH = 1.05, HUB = 3, REACH = 19;
    public static final int SWEEP = 40, REVERSAL = 52, BEAM_TICKS = 36;
    public static final int ARMS_END = 202, HUB_PULSE = 122, FINISH = ARMS_END + 26;
    public static final double PULL_RADIUS = 18, PULSE_RADIUS = 4.5;
    public static final int RELEASE = 60, CRUSH = RELEASE + 22;
    public static final int WAVE_GAP = 26, WAVE_LENGTH = 34, SHEAR_SHIFT = 54;
    public static final double WAVE_WIDTH = 0.85, LANE_WIDTH = 1.32;
    public static final int SALVO_GAP = 22, SALVO_RECOVER = 6;
    public static final int SALVO_END = Move.SALVO.impact + 2 * SALVO_GAP, SALVO_BLAST = SALVO_END + 32;
    public static final double BLAST_RADIUS = 3.4, RELAY_RADIUS = 3.75, RELAY_RANGE = 36;
    public static final int RELAY_INTERVAL = 90;

    public static int salvoWave(double t) {
        return Math.clamp((int) ((t - SALVO_RECOVER) / SALVO_GAP), 0, 2);
    }

    public static int volleyTick(int wave) {
        return Move.SALVO.impact + wave * SALVO_GAP;
    }

    public static int fireTick(int wave, int index) {
        return volleyTick(wave) + (wave == 2 ? (spread(wave) - Math.abs(index)) * 3 : 0);
    }

    public static int spread(int wave) { return wave == 2 ? 4 : 3; }

    /** Two gauntlets fire staggered fans, then a crown of gears crosses above the marked point. */
    public Vec3 port(int wave, int index) {
        Vec3 forward = direction();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        if (wave < 2) return origin.add(0, 1.95, 0).add(forward.scale(1.25))
                .add(right.scale(wave == 0 ? 1.22 : -1.22));
        double angle = index * 0.35;
        return origin.add(0, 3.3 + Math.cos(angle) * 2.25, 0).add(right.scale(Math.sin(angle) * 3.9));
    }

    public Vec3 shotDirection(int wave, int index) {
        Vec3 delta = aim.subtract(port(wave, index));
        if (wave == 2) {
            Vec3 forward = direction();
            return delta.add(new Vec3(-forward.z, 0, forward.x).scale(-index * 1.16)).normalize();
        }
        return delta.normalize().yRot((index + (wave == 0 ? 0 : 0.5F)) * 0.162F);
    }

    public static double waveRadius(double age) {
        return 1.4 + age * 0.55;
    }

    public static int firstLane(int pass) { return pass == 0 ? -2 : -3; }

    public static int shearWindup(int pass) {
        return pass == 0 ? Move.SHEAR.impact : SHEAR_SHIFT - Move.SHEAR.impact;
    }

    public static double shearTime(int pass, double elapsed) {
        return elapsed - (pass == 0 ? Move.SHEAR.impact : SHEAR_SHIFT);
    }

    public static double bladeHeight(double dt) {
        // Hold high to keep the floor visible, then drop over six ticks.
        double drop = Math.clamp(1 + dt / 6, 0, 1);
        return 0.04 + 3.1 * (1 - drop * drop);
    }

    public Vec3 lane(int index, double along) {
        Vec3 forward = direction();
        return aim.add(forward.scale(along)).add(-forward.z * index * 3, 0, forward.x * index * 3);
    }

    public boolean inLane(Vec3 at, boolean shifted) {
        Vec3 relative = at.subtract(aim);
        Vec3 forward = direction();
        if (Math.abs(relative.y) > 3 || Math.abs(relative.dot(forward)) > 9) return false;
        double across = relative.z * forward.x - relative.x * forward.z;
        for (int i = firstLane(shifted ? 1 : 0); i <= 3; i += 2)
            if (Math.abs(across - i * 3) <= LANE_WIDTH) return true;
        return false;
    }

    public boolean inArm(Vec3 at, double time) {
        Vec3 offset = at.subtract(origin);
        double radius = offset.horizontalDistance();
        if (offset.y < -1 || offset.y > 2.5 || radius < HUB || radius > REACH) return false;
        Vec3 arm = arm(0, time);
        // The four arms form two perpendicular lines.
        return Math.min(Math.abs(offset.dot(arm)), Math.abs(offset.x * arm.z - offset.z * arm.x)) <= ARM_WIDTH;
    }

    /** Preserve vertical movement and lateral dodges. Crouching braces against the pull. */
    public Vec3 traction(Vec3 at, Vec3 velocity, boolean braced) {
        Vec3 delta = origin.subtract(at);
        if (delta.lengthSqr() > PULL_RADIUS * PULL_RADIUS || delta.horizontalDistance() <= 2.5) return velocity;
        Vec3 inward = delta.multiply(1, 0, 1).normalize();
        double speed = velocity.dot(inward);
        double force = braced ? 0.045 : 0.21;
        double cap = braced ? 0.10 : 0.47;
        return velocity.add(inward.scale(Math.clamp(cap - speed, 0, force)));
    }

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

    /** Five accelerating quarter turns over eight seconds. */
    public static double rotation(double progress) {
        return (0.75 + 0.25 * progress) * progress * 2.5 * Math.PI;
    }

    public Vec3 arm(int index, double time) {
        Vec3 forward = direction();
        double t = Math.clamp((time - Move.FINALE.impact) / (ARMS_END - Move.FINALE.impact), 0, 1);
        double a = Math.atan2(forward.z, forward.x) + index * Math.PI / 2 + rotation(t);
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
