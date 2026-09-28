package cn.blockforge.generated.geargiant1211ngear.client.ponder;

import cn.blockforge.generated.geargiant1211ngear.GeneratedMod;
import cn.blockforge.generated.geargiant1211ngear.registry.ModItems;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/**
 * 把本模组的 Ponder（思索）场景注册给 Create 内置的 Ponder 系统：
 * 手持齿轮巨人核心长按 W 键即可查看使用方法。
 */
public final class GearGiantPonderPlugin implements PonderPlugin {

    /** 场景 ID：对应结构 {@code assets/gear_giant/ponder/gear_giant_core.nbt}。 */
    public static final String SCENE_CORE = "gear_giant_core";

    @Override
    public String getModId() {
        return GeneratedMod.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemLike> scenes =
                helper.withKeyFunction(item -> BuiltInRegistries.ITEM.getKey(item.asItem()));
        scenes.forComponents(ModItems.GEAR_GIANT_CORE.get())
                .addStoryBoard(SCENE_CORE, GearGiantPonderScenes::core);
    }
}
