package cn.blockforge.generated.geargiant1211ngear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GearTrophyBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<GearTrophyBlock> CODEC = simpleCodec(GearTrophyBlock::new);
    private static final VoxelShape NORTH = Shapes.or(box(2, 0, 3, 14, 4, 13), box(2, 4, 5, 14, 16, 11));
    private static final VoxelShape EAST = Shapes.or(box(3, 0, 2, 13, 4, 14), box(5, 4, 2, 11, 16, 14));

    public GearTrophyBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<GearTrophyBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        Direction face = state.getValue(FACING);
        // 金色微光从齿轮轴心两面缓缓升起。
        double offset = random.nextBoolean() ? 0.23 : -0.18;
        level.addParticle(ParticleTypes.WAX_ON,
                pos.getX() + 0.5 + face.getStepX() * offset + random.nextGaussian() * 0.04,
                pos.getY() + 0.625 + random.nextGaussian() * 0.04,
                pos.getZ() + 0.5 + face.getStepZ() * offset + random.nextGaussian() * 0.04,
                0, 1.2, 0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? EAST : NORTH;
    }
}
