package cn.blockforge.generated.geargiant1211ngear;

import cn.blockforge.generated.geargiant1211ngear.block.GearGiantCoreBlock;
import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.GearProjectileEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.GearlingEntity;
import cn.blockforge.generated.geargiant1211ngear.entity.HookClawEntity;
import cn.blockforge.generated.geargiant1211ngear.registry.ModBlocks;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GeneratedMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GearGiantGameTests {
    @GameTest(template = "foundry", batch = "kinetics", timeoutTicks = 530)
    public static void poweredCores(GameTestHelper test) {
        var level = test.getLevel();
        var first = test.absolutePos(new BlockPos(4, 3, 7));
        var second = first.east(6);
        var region = new AABB(Vec3.atCenterOf(first), Vec3.atCenterOf(second)).inflate(5);
        var core = ModBlocks.GEAR_GIANT_CORE.get();
        for (BlockPos site : new BlockPos[]{first, second}) {
            level.setBlockAndUpdate(site, core.defaultBlockState());
            level.setBlockAndUpdate(site.above(3).south(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(site.west(), BuiltInRegistries.BLOCK.get(
                    ResourceLocation.parse("create:creative_motor")).defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.EAST));
        }
        test.runAtTickTime(60, () -> {
            for (BlockPos site : new BlockPos[]{first, second}) {
                test.assertTrue(level.getBlockState(site).getValue(GearGiantCoreBlock.CHARGING), "Create motor did not charge core");
            }
        });
        test.runAtTickTime(230, () -> {
            test.assertTrue(level.getEntitiesOfClass(GearGiantEntity.class, region).isEmpty(), "Giant spawned in ceiling");
            for (BlockPos site : new BlockPos[]{first, second}) {
                test.assertTrue(level.getBlockState(site).is(core), "Blocked summon consumed core");
                level.removeBlock(site.above(3).south(), false);
            }
        });
        test.runAtTickTime(475, () -> {
            var giants = level.getEntitiesOfClass(GearGiantEntity.class, region);
            test.assertTrue(giants.size() == 1, "Two cores finishing together must summon exactly one Giant");
            test.assertTrue(level.getBlockState(first).is(core) != level.getBlockState(second).is(core), "Wrong number of cores consumed");
            giants.forEach(GearGiantEntity::discard);
            test.succeed();
        });
    }

    @GameTest(template = "foundry")
    public static void separateOwners(GameTestHelper test) {
        var first = test.spawn(ModEntities.GEAR_GIANT.get(), 4, 4, 7);
        var second = test.spawn(ModEntities.GEAR_GIANT.get(), 10, 4, 7);
        var firstLink = test.spawn(ModEntities.GEARLING.get(), 4, 4, 4);
        var otherLink = test.spawn(ModEntities.GEARLING.get(), 10, 4, 4);
        firstLink.bind(first);
        otherLink.bind(second);
        first.kill();
        test.runAtTickTime(12, () -> {
            test.assertTrue(firstLink.isRemoved(), "Dead Giant left a live servant");
            test.assertTrue(otherLink.isAlive() && otherLink.belongsTo(second), "Unrelated servant was removed or reassigned");
            test.succeed();
        });
    }

    private static void checkDamage(GameTestHelper test, GearGiantEntity giant, double phaseScale) {
        double attack = giant.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double expected = attack * phaseScale * 0.8;
        test.assertTrue(Math.abs(giant.meleeDamage() - expected) < 0.001, "Wrong melee damage");
        double skill = 7 * ModConfigs.SKILL_DAMAGE_SCALE.get() * 0.8;
        test.assertTrue(Math.abs(giant.scaledSkillDamage(7) - skill) < 0.001, "Wrong skill damage");
    }

    @GameTest(template = "foundry", timeoutTicks = 330)
    public static void transmission(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        checkDamage(test, giant, 1.1);
        giant.setHealth(giant.getMaxHealth() * 0.49F);
        int shift = ModConfigs.GIANT_PHASE_INVULN_TICKS.get();
        test.runAtTickTime(4, () -> {
            test.assertTrue(giant.getGiantPhase() == 2, "Phase threshold");
            if (shift > 4) {
                test.assertTrue(giant.isPhaseInvulnerable() && !giant.isStaggered(), "Overlapping timers");
                test.assertFalse(giant.hurt(giant.damageSources().generic(), 12), "Shift let damage through");
            }
        });
        test.runAtTickTime(shift + 55, () -> test.assertTrue(giant.isStaggered()
                && !giant.isPhaseInvulnerable(), "Exposure must last 60 ticks after shifting"));
        test.runAtTickTime(shift + 66, () -> {
            test.assertTrue(giant.isShieldActive(), "Second phase did not deploy");
            test.assertTrue(giant.plan().move() == GearAttack.Move.TRACTION, "Missing second-phase opening pull");
            var servants = test.getLevel().getEntitiesOfClass(GearlingEntity.class,
                    giant.getBoundingBox().inflate(9), s -> s.belongsTo(giant));
            checkDamage(test, giant, 1.2);
            test.assertTrue(servants.size() == 3, "Wrong number of links");
            test.assertTrue(servants.stream().allMatch(s -> s.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5),
                    "Wrong Gearling attack damage");
            test.assertTrue(servants.stream().allMatch(s -> s.getHealth() == 64 && s.getMaxHealth() == 64),
                    "Summons must start with 64 health");
            test.assertFalse(giant.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Resistance before phase three");
            servants.forEach(GearlingEntity::discard);
        });
        test.runAtTickTime(shift + 76, () -> {
            test.assertTrue(!giant.isShieldActive() && giant.isStaggered(), "Link break did not stall the boss");
            test.assertTrue(giant.plan().move() == GearAttack.Move.IDLE, "Interrupted pull was restarted");
            giant.setHealth(giant.getMaxHealth() * 0.24F);
        });
        test.runAtTickTime(shift + 81, () -> {
            test.assertTrue(giant.getGiantPhase() == 3 && !giant.isShieldActive(), "Final phase failed");
            checkDamage(test, giant, 1.3);
            var resistance = giant.getEffect(MobEffects.DAMAGE_RESISTANCE);
            test.assertTrue(resistance != null && resistance.getAmplifier() == 0 && resistance.isInfiniteDuration()
                    && !resistance.isVisible(), "Expected permanent Resistance I without particles");
            giant.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        });
        test.runAtTickTime(shift + 84, () -> {
            test.assertTrue(giant.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Resistance did not return after removal");
            test.succeed();
        });
    }

    @GameTest(template = "foundry")
    public static void snapshot(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        var center = giant.position();
        Vec3 aim = center.add(1, 0, 0);
        var plan = new GearAttack(GearAttack.Move.FINALE, test.getLevel().getGameTime(), center, aim);
        giant.setPlan(plan);
        test.assertTrue(giant.plan().equals(plan), "Network snapshot lost target or time");
        test.assertTrue(plan.arm(0, 0).distanceTo(new Vec3(1, 0, 0)) < 0.001, "Initial warning");
        test.assertTrue(plan.arm(0, GearAttack.ARMS_END).distanceTo(plan.arm(1, 0)) < 0.001, "Sweep angle");
        test.assertTrue(GearAttack.distanceToLine(center.add(4, 0, 0), center, aim) == 3, "Beam end cap");
        giant.expose(30);
        test.assertTrue(giant.plan().move() == GearAttack.Move.IDLE && giant.isStaggered(), "Interrupted attack survived");
        test.succeed();
    }

    @GameTest(template = "foundry")
    public static void blockedHook(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        var center = giant.position();
        var level = test.getLevel();
        giant.setPlan(new GearAttack(GearAttack.Move.HOOK, level.getGameTime(), center, center.add(6, 0, 0)));
        var claw = new HookClawEntity(ModEntities.HOOK_CLAW.get(), giant, level);
        claw.setPos(center.add(0, 1, 0));
        claw.setDeltaMovement(1.65, 0, 0);
        level.setBlockAndUpdate(BlockPos.containing(claw.position().add(3, 0, 0)), Blocks.STONE.defaultBlockState());
        level.addFreshEntity(claw);
        test.runAtTickTime(6, () -> {
            test.assertTrue(claw.isRemoved() && !giant.isHookReeling(), "Grapple passed through cover");
            test.succeed();
        });
    }

    @GameTest(template = "foundry")
    public static void trophyLight(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(7, 4, 7));
        level.setBlockAndUpdate(pos, ModBlocks.GEAR_TROPHY.get().defaultBlockState());
        test.runAtTickTime(20, () -> {
            test.assertTrue(level.getBrightness(LightLayer.BLOCK, pos) == 15, "Trophy did not light up");
            test.assertTrue(level.getBrightness(LightLayer.BLOCK, pos.east(5)) >= 10, "Light did not spread");
            level.removeBlock(pos, false);
        });
        test.runAtTickTime(40, () -> {
            test.assertTrue(level.getBrightness(LightLayer.BLOCK, pos) < 15, "Removed trophy left a light source");
            test.succeed();
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 240)
    public static void pursueAfterTwoSkills(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 3, 4, 7);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.runAtTickTime(16, () -> {
            player.setPos(giant.position().add(4, 0, 0));
            giant.setTarget(player);
        });
        test.runAtTickTime(30, () ->
                test.assertTrue(giant.plan().move() == GearAttack.Move.SLAM, "Expected opening slam"));
        test.runAtTickTime(95, () -> {
            var second = giant.plan();
            test.assertTrue(second.move() == GearAttack.Move.TREMOR, "Unexpected delay after first skill");
            var start = giant.position();
            player.setPos(start.add(9, 0, 0));
            int remaining = second.move().duration - second.elapsed(test.getLevel().getGameTime());
            test.runAfterDelay(remaining + 35, () -> {
                test.assertTrue(giant.plan().move() == GearAttack.Move.IDLE, "Attacked during pursuit");
                test.assertTrue(giant.getX() > start.x + 4, "Giant stayed planted during pursuit");
            });
            test.runAfterDelay(remaining + 45, () -> {
                test.assertTrue(giant.plan().move() != GearAttack.Move.IDLE, "Did not resume combat");
                test.succeed();
            });
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 200)
    public static void rushIntoWall(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 4, 4, 7);
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.runAtTickTime(16, () -> {
            player.setPos(giant.position().add(4, 0, 0));
            giant.setTarget(player);
        });
        // Force the second skill to be a rush, then sidestep to the other side of the boss.
        int rushStart = 16 + GearAttack.Move.SLAM.duration + 6;
        test.runAtTickTime(rushStart, () -> {
            var start = giant.position();
            for (int y = 0; y < 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    level.setBlockAndUpdate(BlockPos.containing(start).offset(5, y, z), Blocks.STONE.defaultBlockState());
                }
            }
            giant.setPlan(new GearAttack(GearAttack.Move.RUSH, level.getGameTime(), start, start.add(18, 0, 0)));
            player.setPos(start.add(-2, 0, 0));
        });
        test.runAtTickTime(rushStart + GearAttack.Move.RUSH.impact + 10, () -> {
            test.assertTrue(giant.isStaggered() && giant.plan().move() == GearAttack.Move.IDLE, "Wall did not interrupt rush");
            test.assertTrue(giant.getDeltaMovement().horizontalDistance() < 0.01, "Rush velocity survived collision");
            var wall = giant.position();
            test.runAfterDelay(60, () -> {
                test.assertTrue(giant.canAttackNow() && giant.plan().move() == GearAttack.Move.IDLE,
                        "Stagger consumed the pursuit window");
                test.assertTrue(giant.getX() < wall.x - 2, "Giant failed to move away from wall");
                test.succeed();
            });
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 720)
    public static void pullOnlyOnSecondPhaseEntry(GameTestHelper test) {
        var boss = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        boss.setHealth(boss.getMaxHealth() * 0.49F);
        int transition = ModConfigs.GIANT_PHASE_INVULN_TICKS.get() + 60;
        test.runAtTickTime(transition + 10, () ->
                test.assertTrue(boss.plan().move() == GearAttack.Move.TRACTION, "Pull must start on deployment"));
        test.runAtTickTime(transition + 110, () -> {
            test.assertTrue(boss.plan().move() == GearAttack.Move.IDLE, "Opening pull did not finish");
            boss.setHealth(boss.getMaxHealth() * 0.24F);
        });
        test.runAtTickTime(transition * 2 + 125, () -> {
            test.assertTrue(boss.getGiantPhase() == 3 && boss.canAttackNow(), "Third phase did not start");
            test.assertFalse(boss.plan().move() == GearAttack.Move.TRACTION, "Third phase repeated the pull");
            test.succeed();
        });
    }

    @GameTest(template = "foundry")
    public static void traction(GameTestHelper test) {
        var a = new GearAttack(GearAttack.Move.TRACTION, 0, Vec3.ZERO, new Vec3(1, 0, 0));
        var at = new Vec3(9, 0, 0);
        var v = new Vec3(0, 0.32, 0.12);
        Vec3 pulled = a.traction(at, v, false);
        test.assertTrue(pulled.x < 0 && pulled.y == v.y && pulled.z == v.z, "Pull broke jump or strafe");
        test.assertTrue(a.traction(at, v, true).x > pulled.x, "Sneaking must reduce traction");
        test.assertTrue(a.traction(at.scale(3), v, false).equals(v), "Pulled player outside radius");
        test.assertTrue(a.traction(Vec3.ZERO, v, false).equals(v), "Pulled player through hub");
        test.succeed();
    }

    @GameTest(template = "foundry")
    public static void movingHazards(GameTestHelper test) {
        var target = new Vec3(7, 0, 7);
        var a = new GearAttack(GearAttack.Move.SHEAR, 0, Vec3.ZERO, target);
        test.assertTrue(a.inLane(target, false) && !a.inLane(target, true), "Lane swap did not open the center");
        for (int pass = 0; pass < 2; pass++) {
            int impact = pass == 0 ? a.move().impact : GearAttack.SHEAR_SHIFT;
            test.assertTrue(GearAttack.bladeHeight(GearAttack.shearTime(pass, impact)) < 0.1,
                    "Blade missed its impact frame");
            test.assertTrue(GearAttack.bladeHeight(GearAttack.shearTime(pass, impact - 6)) > 3,
                    "Blade obstructed warning");
        }
        Vec3 side = a.lane(1, 4);
        test.assertTrue(!a.inLane(side, false) && a.inLane(side, true), "Rotated lane mismatch");
        test.assertFalse(a.inLane(a.lane(0, 10), false), "Hit beyond end of blade");
        var spin = new GearAttack(GearAttack.Move.FINALE, 0, Vec3.ZERO, target);
        int passes = 0;
        boolean inside = false;
        for (int t = spin.move().impact; t < GearAttack.ARMS_END; t++) {
            boolean hit = spin.inArm(new Vec3(17, 0, 0), t);
            if (hit && !inside) passes++;
            inside = hit;
            test.assertFalse(spin.inArm(new Vec3(1, 0, 0), t), "Arm reached inside hub");
        }
        test.assertTrue(passes == 5, "Expected five separate blade passes");
        test.succeed();
    }

    @GameTest(template = "foundry", timeoutTicks = 150)
    public static void staggeredVolleys(GameTestHelper test) {
        var boss = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        var level = test.getLevel();
        int start = 16;
        test.runAtTickTime(start, () -> {
            Vec3 origin = boss.position();
            var a = new GearAttack(GearAttack.Move.SALVO, level.getGameTime(), origin, origin.add(0, 1, 9));
            boss.setPlan(a);
            test.assertTrue(a.port(0, 0).x < origin.x && a.port(1, 0).x > origin.x, "Fan ports not mirrored");
            test.assertTrue(a.port(2, 0).y > a.port(2, 4).y, "Crown must arch above the boss");
            test.assertTrue(a.shotDirection(2, 4).x > 0 && a.shotDirection(2, -4).x < 0, "No crossfire");
        });
        int[] releases = {22, 44, 66, 69, 72, 75, 78};
        int[] expected = {7, 7, 2, 2, 2, 2, 1};
        for (int i = 0; i < releases.length; i++) {
            int batch = i;
            test.runAtTickTime(start + releases[i] + 2, () -> {
                var gears = level.getEntitiesOfClass(GearProjectileEntity.class, boss.getBoundingBox().inflate(10),
                        gear -> gear.getOwner() == boss && gear.tickCount < 3);
                test.assertTrue(gears.size() == expected[batch], "Missing gears on batch " + batch + ": " + gears.size());
                double damage = (batch >= 2 ? 6.5 : 5.5) * ModConfigs.SKILL_DAMAGE_SCALE.get() * 0.8;
                test.assertTrue(gears.stream().allMatch(gear -> Math.abs(gear.getGearDamage() - damage) < 0.001),
                        "Barrage damage did not scale exactly once");
                test.assertTrue(gears.stream().allMatch(gear -> gear.isOvercharged() == (batch >= 2)),
                        "Wrong gear type on batch " + batch);
            });
        }
        int last = GearAttack.fireTick(2, 0);
        test.runAtTickTime(start + last + 3, () -> boss.expose(40));
        test.runAtTickTime(start + last + 6, () -> {
            test.assertTrue(boss.plan().move() == GearAttack.Move.IDLE, "Blast survived interrupt");
            test.assertTrue(level.getEntitiesOfClass(GearProjectileEntity.class, boss.getBoundingBox().inflate(50),
                    gear -> gear.getOwner() == boss).isEmpty(), "Detached barrage after stagger");
            test.succeed();
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 340)
    public static void interruptRelay(GameTestHelper test) {
        var boss = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        var level = test.getLevel();
        int start = ModConfigs.GIANT_PHASE_INVULN_TICKS.get() + 70;
        boss.setHealth(boss.getMaxHealth() * 0.48F);
        test.runAtTickTime(start, () -> {
            var origin = boss.position();
            test.assertTrue(boss.isShieldActive(), "No shield");
            boss.setPlan(new GearAttack(GearAttack.Move.SALVO, level.getGameTime(), origin, origin.add(0, 1, 6)));
            boss.setRelay(new GearAttack(GearAttack.Move.RELAY, level.getGameTime(), origin, origin.add(3, 0, 0)));
        });
        test.runAtTickTime(start + 12, () -> {
            test.assertTrue(boss.relay().move() == GearAttack.Move.RELAY && boss.plan().move() == GearAttack.Move.SALVO,
                    "Cannon displaced primary attack");
            level.getEntitiesOfClass(GearlingEntity.class, boss.getBoundingBox().inflate(12),
                    gear -> gear.belongsTo(boss)).forEach(GearlingEntity::discard);
        });
        test.runAtTickTime(start + 19, () -> {
            test.assertTrue(boss.relay().move() == GearAttack.Move.IDLE && boss.plan().move() == GearAttack.Move.IDLE
                    && boss.isStaggered(), "Shield break left cannon or main attack active");
            test.succeed();
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 300)
    public static void finalStall(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
        test.runAtTickTime(15, () -> {
            Vec3 center = giant.position();
            giant.setPlan(new GearAttack(GearAttack.Move.FINALE, test.getLevel().getGameTime(), center, center.add(1, 0, 0)));
        });
        test.runAtTickTime(15 + GearAttack.FINISH + 13, () -> {
            test.assertTrue(giant.isStaggered() && giant.plan().move() == GearAttack.Move.IDLE, "No opening after finale");
            test.succeed();
        });
    }
}
