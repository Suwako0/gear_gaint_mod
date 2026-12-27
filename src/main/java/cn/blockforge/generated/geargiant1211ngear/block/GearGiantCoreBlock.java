package cn.blockforge.generated.geargiant1211ngear.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import cn.blockforge.generated.geargiant1211ngear.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 齿轮巨人核心：Create 6 标准动力网络的一个轴连接负载。
 * 轴必须与方块状态中的 {@link #AXIS} 对齐，只有真实接入的传动网络才会把速度与应力传给核心。
 *
 * <p>核心只允许水平朝向（X/Z 轴）：接口贴图固定画在侧面，受力面也固定是侧面。
 * 刻意屏蔽 Y 轴——一是巨人召唤时会在核心正上方现身，顶面必须留空；
 * 二是核心通常直接落地摆放，底面几乎无法搭接传动，若默认落在 Y 轴，
 * 玩家会发现能接动力的两个面（上/下）恰好都用不了。</p>
 */
public class GearGiantCoreBlock extends KineticBlock implements IBE<GearGiantCoreBlockEntity> {
    public static final BooleanProperty CHARGING = BooleanProperty.create("charging");
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction.Axis> AXIS =
            BlockStateProperties.AXIS;

    public static final MapCodec<GearGiantCoreBlock> CODEC = simpleCodec(GearGiantCoreBlock::new);

    private static final VoxelShape SHAPE = Shapes.or(
            box(1, 0, 1, 15, 3, 15),
            box(2, 3, 2, 14, 12, 14),
            box(1, 12, 1, 15, 16, 15));

    public GearGiantCoreBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(AXIS, Direction.Axis.X)
                .setValue(CHARGING, false));
    }

    @Override
    protected MapCodec<? extends KineticBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(AXIS, CHARGING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 站着往下看放置（最常见的落地摆放）命中的是下方方块的“上”面，clickedFace 轴为 Y；
        // 这种情况改用玩家的水平朝向来决定轴，保证核心永远落在 X/Z 轴上。
        Direction.Axis axis = context.getClickedFace().getAxis();
        if (axis == Direction.Axis.Y) {
            axis = context.getHorizontalDirection().getAxis();
        }
        return this.defaultBlockState().setValue(AXIS, axis);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    /**
     * 扳手旋转核心时只在 X/Z 之间切换，绝不落到 Y 轴——受力面（=接口贴图所在面）
     * 必须始终是玩家能够正常搭接传动的侧面。
     */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction face) {
        Direction.Axis next = state.getValue(AXIS) == Direction.Axis.X
                ? Direction.Axis.Z
                : Direction.Axis.X;
        return state.setValue(AXIS, next);
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof GearGiantCoreBlockEntity core) {
            core.setActivator(player.getUUID());
        }
    }

    @Override
    public Class<GearGiantCoreBlockEntity> getBlockEntityClass() {
        return GearGiantCoreBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GearGiantCoreBlockEntity> getBlockEntityType() {
        return ModEntities.GEAR_CORE.get();
    }
}
