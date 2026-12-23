package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 横写时从哪一头念起；竖写的不看这个。 */
public enum ReadingDirection implements StringRepresentable {
    RIGHT_TO_LEFT("right_to_left"),
    LEFT_TO_RIGHT("left_to_right");

    public static final Codec<ReadingDirection> CODEC = StringRepresentable.fromEnum(ReadingDirection::values);
    private final String name;

    ReadingDirection(String name) {
        this.name = name;
    }

    public String translationKey() {
        return "plaque_direction.meridian_plaques." + name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
