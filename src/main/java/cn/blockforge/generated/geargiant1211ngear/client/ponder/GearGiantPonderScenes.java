package cn.blockforge.generated.geargiant1211ngear.client.ponder;

import cn.blockforge.generated.geargiant1211ngear.block.GearGiantCoreBlock;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 齿轮巨人核心的 Ponder（思索）场景：放置核心 → 找到圆形接口 → 接入机械动力传动
 * → 应力充能 → 巨人现身与核心爆碎。
 *
 * <p>所有方块（3×3 石台、核心、两格动力轴）都预置在结构
 * {@code assets/gear_giant/ponder/gear_giant_core.nbt} 里，场景只做显示、高亮与文字解说，
 * 不在运行时往思索世界放置新的动力方块——那会让 Create 的动力网络在虚拟世界里反复传播。</p>
 */
public final class GearGiantPonderScenes {

    public static void core(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("gear_giant_core", "Gear Giant Core");
        scene.configureBasePlate(3, 1, 3);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos core = new BlockPos(2, 1, 2);
        BlockPos shaftA = new BlockPos(3, 1, 2);
        BlockPos shaftB = new BlockPos(4, 1, 2);

        scene.world().showSection(util.select().fromTo(1, 0, 1, 3, 1, 3), Direction.UP);
        scene.idle(20);

        scene.overlay().showText(70)
                .text("齿轮巨人核心是唤醒齿轮巨人的祭台方块，放置后需要机械动力的旋转应力来驱动。")
                .pointAt(util.vector().topOf(core))
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().showOutline(PonderPalette.GREEN, "core_port", util.select().position(core), 70);
        scene.overlay().showText(70)
                .text("核心沿轴向的两个端面画着圆形接口，只有这两个面能接入动力。")
                .pointAt(util.vector().blockSurface(core, Direction.EAST))
                .placeNearTarget();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(shaftA, shaftB), Direction.EAST);
        scene.idle(20);
        scene.overlay().showText(70)
                .text("在接口面上接上传动：动力轴、齿轮、齿轮箱、传送带等任意结构都可以接力。")
                .pointAt(util.vector().topOf(shaftA))
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().showText(70)
                .text("动力源不限：手摇轮、水车、蒸汽机、引擎都行，只要网络实际转速达到 16 RPM。")
                .pointAt(util.vector().topOf(shaftB))
                .placeNearTarget();
        scene.idle(80);

        scene.world().cycleBlockProperty(core, GearGiantCoreBlock.CHARGING);
        scene.idle(15);
        scene.overlay().showText(70)
                .text("应力足够时核心开始充能，持续约 10 秒；网络过载（红烟）时不会充能。")
                .pointAt(util.vector().topOf(core))
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().showText(70)
                .text("充能完成：齿轮巨人现身，核心随后过载爆碎消失，不会破坏周围地形。")
                .pointAt(util.vector().topOf(core))
                .placeNearTarget();
        scene.effects().indicateSuccess(core);
        scene.idle(60);
        scene.markAsFinished();
    }

    private GearGiantPonderScenes() {
    }
}
