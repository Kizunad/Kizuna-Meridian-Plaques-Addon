package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 横匾：2～5 格宽，以 MID 那格为中心贴墙。4、5 格宽的占左中右三格。 */
public final class LintelBlock extends PlaqueBlock {
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 2, 5);
    public static final EnumProperty<PlaquePart> PART = EnumProperty.create("part", PlaquePart.class,
            PlaquePart.MID, PlaquePart.LEFT, PlaquePart.RIGHT);
    private static final int SPLIT_FROM = 4;
    private static final int DEFAULT_WIDTH = 3;
    private static final int MIN_WIDTH = 2;
    private static final int CHARACTERS = 5;
    private static final VoxelShape SHAPE = Block.box(0, 0, 11, 16, 16, 16);
    private static final MapCodec<LintelBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(LintelBlock::ink), propertiesCodec())
            .apply(fields, LintelBlock::new));

    public LintelBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false)
                .setValue(WIDTH, DEFAULT_WIDTH).setValue(PART, PlaquePart.MID));
    }

    @Override
    protected MapCodec<LintelBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD, WIDTH, PART);
    }

    /** 先按三格宽放，两边不够就放两格宽的；更宽的放好后在编辑界面里改。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        for (int width = DEFAULT_WIDTH; width >= MIN_WIDTH; width--) {
            BlockState sized = state.setValue(WIDTH, width);
            if (supported(sized, context.getLevel(), context.getClickedPos())
                    && hasRoom(context.getLevel(), context.getClickedPos(), sized)) {
                return sized;
            }
        }
        return null;
    }

    @Override
    public List<Integer> sizes() {
        return List.of(2, 3, 4, 5);
    }

    @Override
    public int size(BlockState state) {
        return state.getValue(WIDTH);
    }

    @Override
    public BlockState withSize(BlockState state, int size) {
        return state.setValue(WIDTH, size);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    public boolean canSign() {
        return true;
    }

    @Override
    public boolean column() {
        return false;
    }

    @Override
    public ReadingDirection defaultDirection() {
        return ReadingDirection.RIGHT_TO_LEFT;
    }

    @Override
    public String faceKey(BlockState state) {
        return builtInRegistryHolder().key().identifier().getPath() + "_" + size(state)
                + (state.getValue(OLD) ? "_old" : "");
    }

    @Override
    protected PlaquePart part(BlockState state) {
        return state.getValue(PART);
    }

    @Override
    protected BlockState withPart(BlockState state, PlaquePart part) {
        return state.setValue(PART, part);
    }

    @Override
    protected Map<PlaquePart, Step> extras(BlockState state) {
        if (size(state) < SPLIT_FROM) {
            return Map.of();
        }
        Direction left = viewerLeft(state);
        return Map.of(PlaquePart.LEFT, new Step(left, 1), PlaquePart.RIGHT, new Step(left.getOpposite(), 1));
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        Direction left = viewerLeft(state);
        int reach = size(state) < SPLIT_FROM ? 1 : 2;
        return List.of(main.relative(left, reach), main.relative(left, -reach));
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }
}
