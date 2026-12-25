package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 抱柱联的一条，2～4 格高。一副是两条，各写各的，看联的人右手边是上联。 */
public final class CoupletBlock extends TallPlaqueBlock {
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 2, 4);
    public static final EnumProperty<PlaquePart> PART = EnumProperty.create("part", PlaquePart.class,
            PlaquePart.MID, PlaquePart.UP1, PlaquePart.UP2, PlaquePart.UP3);
    private static final int CHARACTERS = 9;
    private static final VoxelShape SHAPE = Block.box(1.6, 0, 11.8, 14.4, 16, 16);
    private static final MapCodec<CoupletBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(CoupletBlock::ink), propertiesCodec())
            .apply(fields, CoupletBlock::new));

    public CoupletBlock(InkColor ink, Properties properties) {
        super(ink, properties);
    }

    @Override
    protected MapCodec<CoupletBlock> codec() {
        return CODEC;
    }

    @Override
    protected IntegerProperty height() {
        return HEIGHT;
    }

    @Override
    protected EnumProperty<PlaquePart> partProperty() {
        return PART;
    }

    @Override
    protected Direction placedFacing(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
    }

    @Override
    public List<Integer> sizes() {
        return List.of(2, 3, 4);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }
}
