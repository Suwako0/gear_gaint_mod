package cn.blockforge.generated.geargiant1211ngear;

import cn.blockforge.generated.geargiant1211ngear.block.GearGiantCoreBlock;
import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.entity.GearAttack;
import cn.blockforge.generated.geargiant1211ngear.entity.GearGiantEntity;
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

    @GameTest(template = "foundry", timeoutTicks = 330)
    public static void transmission(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 7, 4, 7);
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
            var servants = test.getLevel().getEntitiesOfClass(GearlingEntity.class,
                    giant.getBoundingBox().inflate(9), s -> s.belongsTo(giant));
            test.assertTrue(servants.size() == 2, "Wrong number of links");
            servants.forEach(GearlingEntity::discard);
        });
        test.runAtTickTime(shift + 76, () -> {
            test.assertTrue(!giant.isShieldActive() && giant.isStaggered(), "Link break did not stall the boss");
            giant.setHealth(giant.getMaxHealth() * 0.24F);
        });
        test.runAtTickTime(shift + 81, () -> {
            test.assertTrue(giant.getGiantPhase() == 3 && !giant.isShieldActive(), "Final phase failed");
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
    public static void rushIntoWall(GameTestHelper test) {
        var giant = test.spawn(ModEntities.GEAR_GIANT.get(), 4, 4, 7);
        var level = test.getLevel();
        test.runAtTickTime(16, () -> {
            var start = giant.position();
            for (int y = 0; y < 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    level.setBlockAndUpdate(BlockPos.containing(start).offset(5, y, z), Blocks.STONE.defaultBlockState());
                }
            }
            giant.setPlan(new GearAttack(GearAttack.Move.RUSH, level.getGameTime(), start, start.add(18, 0, 0)));
        });
        test.runAtTickTime(16 + GearAttack.Move.RUSH.impact + 10, () -> {
            test.assertTrue(giant.isStaggered() && giant.plan().move() == GearAttack.Move.IDLE, "Wall did not interrupt rush");
            test.assertTrue(giant.getDeltaMovement().horizontalDistance() < 0.01, "Rush velocity survived collision");
            test.succeed();
        });
    }

    @GameTest(template = "foundry", timeoutTicks = 160)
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
