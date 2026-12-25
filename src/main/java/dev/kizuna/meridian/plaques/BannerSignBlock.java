package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 酒旗、幌子：墙上挑出一根杆，布垂到下面那格，两面都写字。布由客户端画，会摆。 */
public final class BannerSignBlock extends SinglePlaqueBlock {
    private static final int CHARACTERS = 2;
    private static final VoxelShape SHAPE = Block.box(6, 0, 0, 10, 15.4, 16);
    private static final MapCodec<BannerSignBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(BannerSignBlock::ink), propertiesCodec())
            .apply(fields, BannerSignBlock::new));

    public BannerSignBlock(InkColor ink, Properties properties) {
        super(ink, properties);
    }

    @Override
    protected MapCodec<BannerSignBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return supported(state, context.getLevel(), context.getClickedPos())
                && hasRoom(context.getLevel(), context.getClickedPos(), state) ? state : null;
    }

    @Override
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        Direction facing = state.getValue(FACING);
        return holds(level, main.relative(facing.getOpposite()), facing);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        return List.of(main.below());
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }
}
