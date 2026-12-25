package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 字色。旧匾上的字按同一颜色压暗，不另列。 */
public enum InkColor implements StringRepresentable {
    GOLD("gold", 0xE2B24A),
    VERMILION("vermilion", 0xB0281C),
    INK("ink", 0x181412),
    WHITE("white", 0xE8E2D2),
    AZURITE("azurite", 0x2C5C8C);

    public static final Codec<InkColor> CODEC = StringRepresentable.fromEnum(InkColor::values);
    private static final float WEATHERED = 0.78F;
    private static final int CHANNEL = 0xFF;
    private static final int CINNABAR = 0x8E4236;
    private static final int OLD_CINNABAR = 0x7A483E;

    private final String name;
    private final int rgb;

    InkColor(String name, int rgb) {
        this.name = name;
        this.rgb = rgb;
    }

    /** 不带透明度的 RGB。墨色本来就近黑，旧款不再压暗。 */
    public int rgb(boolean old) {
        if (!old || this == INK) {
            return rgb;
        }
        int red = Math.round((rgb >> 16 & CHANNEL) * WEATHERED);
        int green = Math.round((rgb >> 8 & CHANNEL) * WEATHERED);
        int blue = Math.round((rgb & CHANNEL) * WEATHERED);
        return red << 16 | green << 8 | blue;
    }

    /** 描在石头上：朱砂褪了，没有漆面上那么艳；别的颜色照旧。 */
    public int onStone(boolean old) {
        return this == VERMILION ? old ? OLD_CINNABAR : CINNABAR : rgb(old);
    }

    public String translationKey() {
        return "plaque_color.meridian_plaques." + name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
