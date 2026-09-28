package cn.blockforge.generated.geargiant1211ngear.integration;

import cn.blockforge.generated.geargiant1211ngear.config.ModConfigs;
import cn.blockforge.generated.geargiant1211ngear.registry.ModBlocks;
import com.simibubi.create.api.stress.BlockStressValues;

/**
 * Create 6 应力注册。
 *
 * <p>核心是一个真正接入 Create 动力网络的负载：网络容量不足时 Create 会把网络标为过载，
 * {@code KineticBlockEntity#getSpeed()} 随即返回 0，核心自然停止充能。</p>
 */
public final class CreateStressValues {

    public static void register() {
        BlockStressValues.IMPACTS.register(ModBlocks.GEAR_GIANT_CORE.get(),
                () -> ModConfigs.CORE_STRESS_IMPACT.get());
    }

    private CreateStressValues() {
    }
}
