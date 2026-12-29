package cn.blockforge.generated.geargiant1211ngear.entity.goal;

import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack.Move;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.HookClawEntity;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static cn.blockforge.generated.geargiant1211ngear.entity.GearAttack.*;

/** The server locks a plan once. Telegraphs, poses and hit tests read the same clock. */
public final class GearGiantCombatGoal extends Goal {
    private static final int PURSUIT_TICKS = 40;
    private static final double PURSUIT_REACH = 2.8;
    private final GearGiantEntity boss;
    private final Set<Integer> struck = new HashSet<>();
    private final List<Set<Integer>> waveHits = List.of(new HashSet<>(), new HashSet<>());
    private final Map<Integer, Integer> nextArmHit = new HashMap<>();
    private int recovery, beat, phase;
    private int skillsSincePursuit, pursuitTicks;
    private long nextHook, nextRelay;
    private int lastRelayTarget = -1;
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
        waveHits.forEach(Set::clear);
        nextArmHit.clear();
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
                recovery = phase == 3 ? 5 : phase == 2 ? 8 : 12;
            } else {
                run(level, plan, t);
            }
            return;
        }
        LivingEntity target = boss.getTarget();
        if (!eligible(target)) return;
        if (phase != boss.getGiantPhase()) beginPhase(boss.getGiantPhase());
        boss.getLookControl().setLookAt(target, 35, 25);
        double distance = boss.distanceTo(target);
        if (recovery > 0) recovery--;
        if (pursuitTicks > 0) {
            // Start moving immediately, even in the short third-phase recovery.
            if (distance <= PURSUIT_REACH && boss.hasLineOfSight(target)) {
                boss.getNavigation().stop();
            } else if (pursuitTicks % 5 == 0) {
                boss.getNavigation().moveTo(target, 1.15 + 0.1 * phase);
            }
            pursuitTicks--;
            return;
        }
        if (!boss.hasLineOfSight(target) || distance > Math.max(32, ModConfigs.GIANT_HOOK_RANGE.get())
                || recovery > 0 || !boss.onGround()) {
            if (boss.tickCount % 6 == 0) {
                if (distance > 6 || !boss.hasLineOfSight(target)) boss.getNavigation().moveTo(target, 0.95 + 0.1 * phase);
                else boss.getNavigation().stop();
            }
            return;
        }
        startAttack(level, choose(level.getGameTime(), distance), target.position().add(0, 1, 0));
    }

    private void beginPhase(int nextPhase) {
        phase = nextPhase;
        beat = 0;
        skillsSincePursuit = pursuitTicks = 0;
    }

    /** Only the one-shot phase transition starts the pull. It never waits for target acquisition. */
    public void openSecondPhase(ServerLevel level) {
        beginPhase(2);
        LivingEntity target = boss.getTarget();
        Vec3 aim = eligible(target) ? target.position().add(0, 1, 0)
                : boss.position().add(Vec3.directionFromRotation(0, boss.getYRot()));
        startAttack(level, Move.TRACTION, aim);
    }

    private void startAttack(ServerLevel level, Move move, Vec3 aim) {
        beat++;
        previous = move;
        boss.getNavigation().stop();
        Vec3 origin = boss.position();
        Vec3 forward = aim.subtract(origin).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.5) forward = new Vec3(0, 0, 1);
        Vec3 muzzle = origin.add(0, 2.95, 0);
        Vec3 locked = switch (move) {
            case SLAM -> origin.add(forward.scale(2.8));
            case RUSH -> origin.add(forward.scale(RUSH_TICKS * RUSH_SPEED));
            case BEAM -> clip(muzzle, muzzle.add(aim.subtract(muzzle).normalize().scale(48)));
            case VENTS -> aim.add(0, -1, 0);
            case SHEAR -> origin.add(forward.scale(Math.max(1, aim.subtract(origin).horizontalDistance())));
            case FINALE -> origin.add(forward);
            default -> aim;
        };
        boss.setPlan(new GearAttack(move, level.getGameTime(), origin, locked));
        boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
        boss.playSound(SoundEvents.PISTON_CONTRACT, 1.35F, 0.6F);
        if (move == Move.HOOK) nextHook = level.getGameTime()
                + ModConfigs.GIANT_HOOK_COOLDOWN.get() * (phase == 3 ? 3 : 4) / 4;
        switch (move) {
            case PRESS, FINALE, HOOK, BEAM, RUSH, TRACTION, TREMOR, SHEAR, SALVO -> boss.announce(level, "warn." + move.name().toLowerCase(Locale.ROOT));
            default -> {}
        }
        if (move == Move.FINALE || move == Move.BEAM) boss.playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6F);
    }

    private Move choose(long now, double d) {
        int slot = beat % 6;
        boolean alternate = (beat / 6) % 2 != 0;
        if (previous != Move.SALVO && (boss.isShieldActive() && slot == 1
                || phase == 1 && slot == 2 || phase == 3 && slot == 4 && !alternate)) return Move.SALVO;
        if (phase == 3 && slot == 0 && d <= REACH) return Move.FINALE;
        if (phase == 3 && (slot == 3 || slot == 0 && d > REACH) && previous != Move.BEAM) return Move.BEAM;
        if (ModConfigs.GIANT_HOOK_ENABLED.get() && now >= nextHook && d >= ModConfigs.GIANT_HOOK_MIN_DISTANCE.get()
                && d <= ModConfigs.GIANT_HOOK_RANGE.get()) return Move.HOOK;
        if (phase >= 2 && d <= OUTER_RADIUS && (phase == 2 && slot == 1 || alternate && slot == 4)
                && previous != Move.PRESS) return Move.PRESS;
        if ((phase >= 2 && slot == 2 || d >= 20 && previous == Move.SALVO) && previous != Move.SHEAR)
            return Move.SHEAR;
        if (d < 19 && (phase == 1 ? beat % 4 == 1 : slot == 4) && previous != Move.TREMOR) return Move.TREMOR;
        if (phase >= 2 && previous != Move.VENTS && (d > 16 || slot == 5 && !alternate)) return Move.VENTS;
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
        // Count the release once, including rushes and finales that end in a stagger.
        // Only idle ticks with a target spend the pursuit time.
        if (t == impact && ++skillsSincePursuit == 2) {
            skillsSincePursuit = 0;
            pursuitTicks = PURSUIT_TICKS;
        }
        if (t == impact - 6) boss.playSound(SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, 1.25F, 1.6F);
        switch (a.move()) {
            case SLAM -> {
                if (t == impact) {
                    clang();
                    boss.announce(level, "warn.sweep");
                    ring(level, aim, 0, SLAM_RADIUS, 2.6, boss.meleeDamage(), 0.45);
                } else if (t == SWEEP) {
                    boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.7F, 0.55F);
                    ring(level, a.origin(), 0, SWEEP_RADIUS, 0.65, skill(5.5F), 0.32);
                }
            }
            case RUSH -> rush(level, a, t - impact);
            case HOOK -> {
                if (t == impact) {
                    hook = new HookClawEntity(ModEntities.HOOK_CLAW.get(), boss, level);
                    hook.setPos(a.muzzle());
                    hook.setHookDamage(skill(ModConfigs.GIANT_HOOK_DAMAGE.get()) * 1.2F);
                    hook.setDeltaMovement(aim.subtract(a.muzzle()).normalize().scale(1.65));
                    if (!level.addFreshEntity(hook)) hook = null;
                    boss.playSound(SoundEvents.CHAIN_FALL, 1.5F, 0.8F);
                }
            }
            case SALVO -> salvo(level, a, t);
            case PRESS -> {
                if (t == impact || t == REVERSAL) {
                    clang();
                    boolean inner = t == impact;
                    ring(level, a.origin(), inner ? 0 : PRESS_RADIUS, inner ? PRESS_RADIUS : OUTER_RADIUS,
                            2.5, skill(8), 0.46);
                }
            }
            case VENTS -> {
                for (int i = 0; i < 7; i++) {
                    if (t != ventTick(i)) continue;
                    boss.playSound(SoundEvents.PISTON_EXTEND, 1.2F, 0.65F + i * 0.14F);
                    ring(level, a.vent(i), 0, VENT_RADIUS, 3.5, skill(6.5F), 0.65);
                }
            }
            case BEAM -> {
                if (t == impact) boss.playSound(SoundEvents.BEACON_ACTIVATE, 2, 1.8F);
                if (t >= impact && t < impact + BEAM_TICKS && (t - impact) % 10 == 0) {
                    Vec3 end = clip(a.muzzle(), aim);
                    for (Player p : players(level, 50)) {
                        Vec3 chest = p.position().add(0, 1, 0);
                        if (distanceToLine(chest, a.muzzle(), end) <= BEAM_RADIUS && clear(a.muzzle(), chest))
                            hit(p, skill(6.5F), 0);
                    }
                }
            }
            case TRACTION -> traction(level, a, t);
            case TREMOR -> tremor(level, a, t);
            case SHEAR -> {
                if (t == impact || t == SHEAR_SHIFT) {
                    clang();
                    if (t == impact) boss.announce(level, "warn.swap");
                    for (Player p : level.getEntitiesOfClass(Player.class, new AABB(aim, aim).inflate(15, 4, 15),
                            GearGiantCombatGoal::eligible)) {
                        if (a.inLane(p.position(), t == SHEAR_SHIFT) && boss.hasLineOfSight(p))
                            hit(p, skill(8), 0.32);
                    }
                }
            }
            case FINALE -> finale(level, a, t);
            default -> {}
        }
    }

    private void traction(ServerLevel level, GearAttack a, int t) {
        if (t >= a.move().impact && t < RELEASE) {
            if ((t - a.move().impact) % 9 == 0)
                boss.playSound(SoundEvents.BEACON_POWER_SELECT, 1.6F, 0.55F + (t - a.move().impact) / 40F);
            for (Player player : players(level, PULL_RADIUS)) {
                if (!boss.hasLineOfSight(player)) continue;
                Vec3 velocity = player.getDeltaMovement();
                Vec3 next = a.traction(player.position(), velocity, player.isShiftKeyDown());
                if (!next.equals(velocity)) {
                    player.setDeltaMovement(next);
                    player.hurtMarked = true;
                }
            }
        } else if (t == RELEASE) {
            boss.announce(level, "warn.crush");
            boss.playSound(SoundEvents.PISTON_CONTRACT, 2, 0.5F);
        } else if (t == CRUSH) {
            clang();
            ring(level, a.origin(), 0, PRESS_RADIUS, 3, skill(10), 0.65);
        }
    }

    private void tremor(ServerLevel level, GearAttack a, int t) {
        for (int i = 0; i < 2; i++) {
            int age = t - a.move().impact - i * WAVE_GAP;
            if (age < 0 || age > WAVE_LENGTH) continue;
            if (age == 0) clang();
            double r = waveRadius(age);
            for (Player p : players(level, r + WAVE_WIDTH)) {
                Vec3 offset = p.position().subtract(a.origin());
                if (offset.y >= -1 && offset.y <= 0.72 && Math.abs(offset.horizontalDistance() - r) <= WAVE_WIDTH
                        && boss.hasLineOfSight(p) && waveHits.get(i).add(p.getId()))
                    hit(p, skill(6), 0.34);
            }
        }
    }

    private void finale(ServerLevel level, GearAttack a, int t) {
        if (t == a.move().impact || t == FINISH || t == HUB_PULSE) clang();
        if (t == HUB_PULSE - 28) boss.announce(level, "warn.pulse");
        if (t == HUB_PULSE) ring(level, a.origin(), 0, PULSE_RADIUS, 2.5, skill(8), 0.42);
        if (t >= a.move().impact && t < ARMS_END) {
            if ((t - a.move().impact) % 20 == 0)
                boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.55F + (t - a.move().impact) / 180F);
            for (Player p : players(level, REACH + 1)) {
                if (t < nextArmHit.getOrDefault(p.getId(), 0) || !a.inArm(p.position(), t)
                        || !boss.hasLineOfSight(p)) continue;
                nextArmHit.put(p.getId(), t + 22);
                hit(p, skill(7), 0.23);
            }
        }
        if (t == ARMS_END) {
            boss.playSound(SoundEvents.PISTON_EXTEND, 1.8F, 0.6F);
            boss.announce(level, "warn.hub");
        }
        if (t == FINISH) ring(level, a.origin(), 0, PRESS_RADIUS, 2.5, skill(10), 0.6);
        if (t == FINISH + 10) boss.expose(46);
    }

    private void rush(ServerLevel level, GearAttack a, int t) {
        if (t < 0 || t > RUSH_TICKS) return;
        Vec3 pos = boss.position();
        if (t == 0) {
            boss.playSound(SoundEvents.PISTON_EXTEND, 1.7F, 0.58F);
            level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.3, pos.z,
                    6, 0.65, 0.12, 0.65, 0.025);
        } else {
            Vec3 from = pos.subtract(a.direction().scale(RUSH_SPEED));
            for (Player p : players(level, 4)) {
                Vec3 at = p.position();
                if (Math.abs(at.y - pos.y) <= 2 && distanceToLine(new Vec3(at.x, pos.y, at.z), from, pos) <= RUSH_WIDTH
                        && boss.hasLineOfSight(p) && struck.add(p.getId())) hit(p, boss.meleeDamage(), 0.4);
            }
            if (boss.horizontalCollision) {
                Vec3 contact = pos.add(a.direction().scale(boss.getBbWidth() * 0.45));
                level.sendParticles(ParticleTypes.CRIT, contact.x, contact.y + 1.5, contact.z,
                        28, 0.5, 0.85, 0.5, 0.48);
                level.sendParticles(ParticleTypes.POOF, contact.x, contact.y + 0.6, contact.z,
                        12, 0.7, 0.4, 0.7, 0.12);
                boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
                boss.expose(42);
                return;
            }
            if (t == RUSH_TICKS) boss.playSound(SoundEvents.PISTON_CONTRACT, 1.35F, 0.75F);
        }
        double speed = t == RUSH_TICKS ? 0 : RUSH_SPEED;
        boss.setDeltaMovement(a.direction().scale(speed).add(0, boss.getDeltaMovement().y, 0));
        boss.hasImpulse = true;
    }

    private void salvo(ServerLevel level, GearAttack a, int t) {
        int wave = salvoWave(t);
        int dt = t - volleyTick(wave);
        // Only lock again between waves. Keep the initial start tick for animation and hit timing.
        if (wave > 0 && dt == SALVO_RECOVER - SALVO_GAP) {
            LivingEntity target = boss.getTarget();
            if (eligible(target) && boss.hasLineOfSight(target) && boss.distanceToSqr(target) <= RELAY_RANGE * RELAY_RANGE)
                boss.setPlan(new GearAttack(Move.SALVO, a.start(), a.origin(), target.position().add(0, 1, 0)));
            boss.playSound(SoundEvents.PISTON_CONTRACT, 1.3F, 0.8F + wave * 0.3F);
            if (wave == 2) boss.announce(level, "warn.crown");
        }
        if (dt >= 0 && t <= fireTick(wave, 0)) {
            boolean fired = false;
            for (int i = -spread(wave); i <= spread(wave); i++) {
                if (t != fireTick(wave, i)) continue;
                Vec3 from = a.port(wave, i);
                if (!clear(a.muzzle(), from)) continue;
                Vec3 dir = a.shotDirection(wave, i);
                GearProjectileEntity gear = new GearProjectileEntity(ModEntities.GEAR_PROJECTILE.get(), boss, level);
                gear.setPos(from);
                gear.setGearDamage(skill(wave == 2 ? 6.5F : 5.5F));
                gear.setOvercharged(wave == 2);
                gear.shoot(dir.x, dir.y, dir.z, 1.32F + wave * 0.16F, 0);
                fired |= level.addFreshEntity(gear);
            }
            if (fired) {
                boss.playSound(SoundEvents.FIRECHARGE_USE, 1.35F, 0.68F + wave * 0.22F + dt * 0.05F);
                if (dt == 0) boss.playSound(SoundEvents.ANVIL_LAND, 0.9F, 1.5F - wave * 0.35F);
            }
        }
        if (t == SALVO_BLAST && clear(a.muzzle(), a.aim())) {
            clang();
            ring(level, a.aim().add(0, -1, 0), 0, BLAST_RADIUS, 3, skill(7), 0.45);
        }
    }

    /** The shield cannon runs in parallel with the regular attack, even while the boss is recovering. */
    public void tickRelay(ServerLevel level, int remaining) {
        GearAttack shot = boss.relay();
        long now = level.getGameTime();
        if (shot.move() == Move.RELAY) {
            int t = shot.elapsed(now);
            if (t >= Move.RELAY.duration) {
                boss.setRelay(GearAttack.IDLE);
            } else if (t == Move.RELAY.impact) {
                boss.playSound(SoundEvents.BEACON_DEACTIVATE, 2, 1.55F);
                ring(level, shot.aim(), 0, RELAY_RADIUS, 3, skill(6), 0.36);
            }
            return;
        }
        if (pursuitTicks > 0 && boss.plan().move() == Move.IDLE) return;
        if (remaining <= Move.RELAY.impact || now < nextRelay) return;
        Player target = players(level, RELAY_RANGE).stream()
                .filter(p -> boss.distanceToSqr(p) <= RELAY_RANGE * RELAY_RANGE && boss.hasLineOfSight(p))
                .min(Comparator.comparing((Player p) -> p.getId() == lastRelayTarget)
                        .thenComparingDouble(p -> boss.distanceToSqr(p))).orElse(null);
        if (target == null) {
            nextRelay = now + 5;
            return;
        }
        lastRelayTarget = target.getId();
        nextRelay = now + RELAY_INTERVAL;
        boss.setRelay(new GearAttack(Move.RELAY, now, boss.position(), target.position()));
        boss.playSound(SoundEvents.BEACON_POWER_SELECT, 1.6F, 1.65F);
        target.displayClientMessage(Component.translatable("gear_giant.warn.relay"), true);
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
