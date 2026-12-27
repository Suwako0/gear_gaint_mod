package cn.blockforge.generated.geargiant1211ngear.entity.goal;

import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack.Move;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.HookClawEntity;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static cn.blockforge.generated.geargiant1211ngear.entity.GearAttack.*;

/** The server locks a plan once. Telegraphs, poses and hit tests read the same clock. */
public final class GearGiantCombatGoal extends Goal {
    private final GearGiantEntity boss;
    private final Set<Integer> struck = new HashSet<>();
    private int recovery, beat, phase;
    private long nextHook;
    private HookClawEntity hook;
    private Move previous = Move.IDLE;

    public GearGiantCombatGoal(GearGiantEntity boss) {
        this.boss = boss;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public boolean canUse() {
        return boss.canAttackNow() && (boss.plan().move() != Move.IDLE || eligible(boss.getTarget()));
    }

    @Override public boolean canContinueToUse() { return canUse(); }

    private static boolean eligible(LivingEntity target) {
        return target instanceof Player player && player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    @Override
    public void stop() {
        boss.getNavigation().stop();
        cancelAttack();
    }

    public void cancelAttack() {
        if (hook != null) hook.discard();
        hook = null;
        boss.setReeling(false);
        boss.setPlan(GearAttack.IDLE);
        struck.clear();
        recovery = 12;
    }

    @Override
    public void tick() {
        if (!boss.canAttackNow() || !(boss.level() instanceof ServerLevel level)) return;
        GearAttack plan = boss.plan();
        if (plan.move() != Move.IDLE) {
            int t = plan.elapsed(level.getGameTime());
            if (t >= plan.move().duration && (hook == null || !hook.isAlive())) {
                cancelAttack();
                recovery = phase == 3 ? 8 : 16;
            } else {
                run(level, plan, t);
            }
            return;
        }
        LivingEntity target = boss.getTarget();
        if (!eligible(target)) return;
        if (phase != boss.getGiantPhase()) {
            phase = boss.getGiantPhase();
            beat = 0;
        }
        boss.getLookControl().setLookAt(target, 35, 25);
        double distance = boss.distanceTo(target);
        if (recovery > 0) recovery--;
        if (!boss.hasLineOfSight(target) || distance > Math.max(32, ModConfigs.GIANT_HOOK_RANGE.get())
                || recovery > 0 || !boss.onGround()) {
            if (boss.tickCount % 6 == 0) {
                if (distance > 6 || !boss.hasLineOfSight(target)) boss.getNavigation().moveTo(target, 0.95 + 0.1 * phase);
                else boss.getNavigation().stop();
            }
            return;
        }
        Move move = choose(level.getGameTime(), distance);
        beat++;
        previous = move;
        boss.getNavigation().stop();
        Vec3 origin = boss.position();
        Vec3 aim = target.position().add(0, 1, 0);
        Vec3 forward = aim.subtract(origin).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.5) forward = new Vec3(0, 0, 1);
        Vec3 muzzle = origin.add(0, 2.95, 0);
        Vec3 locked = switch (move) {
            case SLAM -> origin.add(forward.scale(2.8));
            case RUSH -> origin.add(forward.scale(18));
            case BEAM -> clip(muzzle, muzzle.add(aim.subtract(muzzle).normalize().scale(48)));
            case VENTS -> target.position();
            case FINALE -> origin.add(forward);
            default -> aim;
        };
        boss.setPlan(new GearAttack(move, level.getGameTime(), origin, locked));
        boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
        boss.playSound(SoundEvents.PISTON_CONTRACT, 1.35F, 0.6F);
        if (move == Move.HOOK) nextHook = level.getGameTime()
                + ModConfigs.GIANT_HOOK_COOLDOWN.get() * (phase == 3 ? 3 : 4) / 4;
        switch (move) {
            case PRESS, FINALE, HOOK, BEAM, RUSH -> boss.announce(level, "warn." + move.name().toLowerCase(Locale.ROOT));
            default -> {}
        }
        if (move == Move.FINALE || move == Move.BEAM) boss.playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6F);
    }

    private Move choose(long now, double d) {
        if (phase == 3 && beat % 5 == 0 && d < 17) return Move.FINALE;
        if (phase == 3 && (beat % 5 == 2 || d > 18) && previous != Move.BEAM) return Move.BEAM;
        if (phase >= 2 && d <= 13 && beat % 3 == 0 && previous != Move.PRESS) return Move.PRESS;
        if (ModConfigs.GIANT_HOOK_ENABLED.get() && now >= nextHook && d >= ModConfigs.GIANT_HOOK_MIN_DISTANCE.get()
                && d <= ModConfigs.GIANT_HOOK_RANGE.get()) return Move.HOOK;
        if (phase >= 2 && previous != Move.VENTS && (d > 16 || beat % 3 == 1)) return Move.VENTS;
        if (d <= 5.8 && previous != Move.SLAM) return Move.SLAM;
        if (d > 6 && d < 20 && previous != Move.RUSH && !boss.isShieldActive()) return Move.RUSH;
        return Move.SALVO;
    }

    private void run(ServerLevel level, GearAttack a, int t) {
        int impact = a.move().impact;
        Vec3 aim = a.aim();
        boss.getLookControl().setLookAt(aim.x, aim.y, aim.z, 40, 35);
        float yaw = (float) Math.toDegrees(Math.atan2(-a.direction().x, a.direction().z));
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        if (t == impact - 6) boss.playSound(SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, 1.25F, 1.6F);
        switch (a.move()) {
            case SLAM -> {
                if (t == impact) {
                    clang();
                    boss.announce(level, "warn.sweep");
                    ring(level, aim, 0, SLAM_RADIUS, 2.6, baseDamage(), 0.45);
                } else if (t == SWEEP) {
                    boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.7F, 0.55F);
                    ring(level, a.origin(), 0, SWEEP_RADIUS, 0.65, skill(4), 0.27);
                }
            }
            case RUSH -> rush(level, a, t - impact);
            case HOOK -> {
                if (t == impact) {
                    hook = new HookClawEntity(ModEntities.HOOK_CLAW.get(), boss, level);
                    hook.setPos(a.muzzle());
                    hook.setHookDamage(skill(ModConfigs.GIANT_HOOK_DAMAGE.get()));
                    hook.setDeltaMovement(aim.subtract(a.muzzle()).normalize().scale(1.65));
                    if (!level.addFreshEntity(hook)) hook = null;
                    boss.playSound(SoundEvents.CHAIN_FALL, 1.5F, 0.8F);
                }
            }
            case SALVO -> {
                if (t >= impact && (t - impact) % 12 == 0) volley(level, a, (t - impact) / 12);
            }
            case PRESS -> {
                if (t == impact || t == REVERSAL) {
                    clang();
                    boolean inner = t == impact;
                    ring(level, a.origin(), inner ? 0 : PRESS_RADIUS, inner ? PRESS_RADIUS : OUTER_RADIUS,
                            2.5, skill(6), 0.38);
                }
            }
            case VENTS -> {
                for (int i = 0; i < 7; i++) {
                    if (t != ventTick(i)) continue;
                    boss.playSound(SoundEvents.PISTON_EXTEND, 1.2F, 0.65F + i * 0.14F);
                    ring(level, a.vent(i), 0, VENT_RADIUS, 3.5, skill(5), 0.6);
                }
            }
            case BEAM -> {
                if (t == impact) boss.playSound(SoundEvents.BEACON_ACTIVATE, 2, 1.8F);
                if (t >= impact && t < impact + 24 && (t - impact) % 10 == 0) {
                    Vec3 end = clip(a.muzzle(), aim);
                    for (Player p : players(level, 50)) {
                        Vec3 chest = p.position().add(0, 1, 0);
                        if (distanceToLine(chest, a.muzzle(), end) <= BEAM_RADIUS && clear(a.muzzle(), chest))
                            hit(p, skill(5), 0);
                    }
                }
            }
            case FINALE -> {
                if (t == impact || t == FINISH) clang();
                if (t >= impact && t <= ARMS_END && t % 2 == 0) {
                    for (Player p : players(level, REACH + 1)) {
                        Vec3 offset = p.position().subtract(a.origin());
                        if (offset.y < -1 || offset.y > 2.5 || !boss.hasLineOfSight(p)) continue;
                        double range = offset.horizontalDistance();
                        if (range < HUB || range > REACH) continue;
                        for (int i = 0; i < 4; i++) {
                            Vec3 arm = a.arm(i, t);
                            if (offset.dot(arm) > 0 && Math.abs(offset.x * arm.z - offset.z * arm.x) <= ARM_WIDTH) {
                                if (struck.add(p.getId())) hit(p, skill(6), 0.23);
                                break;
                            }
                        }
                    }
                }
                if (t == ARMS_END) {
                    boss.playSound(SoundEvents.PISTON_EXTEND, 1.8F, 0.6F);
                    boss.announce(level, "warn.hub");
                }
                if (t == FINISH) ring(level, a.origin(), 0, PRESS_RADIUS, 2.5, skill(7), 0.5);
                if (t == FINISH + 10) boss.expose(56);
            }
            default -> {}
        }
    }

    private void rush(ServerLevel level, GearAttack a, int t) {
        if (t < 0 || t > 15) return;
        Vec3 pos = boss.position();
        if (t > 0) {
            Vec3 from = pos.subtract(a.direction().scale(1.2));
            for (Player p : players(level, 4)) {
                Vec3 at = p.position();
                if (Math.abs(at.y - pos.y) <= 2 && distanceToLine(new Vec3(at.x, pos.y, at.z), from, pos) <= RUSH_WIDTH
                        && boss.hasLineOfSight(p) && struck.add(p.getId())) hit(p, baseDamage(), 0.4);
            }
            if (boss.horizontalCollision) {
                boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
                boss.expose(42);
                return;
            }
        }
        double speed = t == 15 ? 0 : 1.2;
        boss.setDeltaMovement(a.direction().scale(speed).add(0, boss.getDeltaMovement().y, 0));
        boss.hasImpulse = true;
    }

    private void volley(ServerLevel level, GearAttack a, int wave) {
        Vec3 delta = a.aim().subtract(a.muzzle());
        Vec3 launch = delta.normalize().add(0, delta.length() * 0.006, 0);
        for (int i = -2; i <= 2; i++) {
            Vec3 dir = launch.yRot((i + 0.5F * (wave % 2)) * 0.23F);
            GearProjectileEntity gear = new GearProjectileEntity(ModEntities.GEAR_PROJECTILE.get(), boss, level);
            gear.setPos(a.muzzle());
            gear.setGearDamage(skill(3.5F));
            gear.shoot(dir.x, dir.y, dir.z, 1.4F, 0);
            level.addFreshEntity(gear);
        }
        boss.playSound(SoundEvents.FIRECHARGE_USE, 1.3F, 0.8F + wave * 0.2F);
    }

    private List<Player> players(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(radius), GearGiantCombatGoal::eligible);
    }

    private void ring(ServerLevel level, Vec3 center, double inner, double outer, double height, float damage, double lift) {
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(center, center)
                .inflate(outer, height + 1, outer), GearGiantCombatGoal::eligible)) {
            Vec3 v = p.position().subtract(center);
            double d = v.horizontalDistance();
            if (d >= inner && d <= outer && v.y >= -1 && v.y <= height && boss.hasLineOfSight(p))
                hit(p, damage, lift);
        }
    }

    private Vec3 clip(Vec3 from, Vec3 to) {
        return boss.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getLocation();
    }

    private boolean clear(Vec3 from, Vec3 to) {
        return clip(from, to).distanceToSqr(to) < 0.001;
    }

    private float baseDamage() { return (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE); }
    private float skill(float damage) { return boss.scaledSkillDamage(damage); }

    private void hit(Player player, float damage, double lift) {
        if (damage > 0 && player.hurt(boss.damageSources().mobAttack(boss), damage) && lift > 0) {
            player.push(0, lift, 0);
            player.hurtMarked = true;
        }
    }

    private void clang() {
        boss.playSound(SoundEvents.ANVIL_LAND, 1.5F, 0.6F);
        boss.playSound(SoundEvents.PISTON_EXTEND, 1.4F, 0.5F);
    }
}
