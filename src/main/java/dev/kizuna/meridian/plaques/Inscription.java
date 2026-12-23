package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

/**
 * 匾上写的东西。字体只记名字，客户端没有这种字体时用后备字体，存档不受影响。
 *
 * @param scale 字号，占满格的百分比
 */
public record Inscription(String text, String signature, Identifier font, InkColor color,
                          ReadingDirection direction, int scale) {
    public static final Identifier DEFAULT_FONT = PlaquesMod.id("kai");
    public static final int FULL_SCALE = 100;
    public static final int MIN_SCALE = 40;
    public static final int MAX_SIGNATURE = 8;
    /** 各种匾里最多的字数；具体哪种匾能写几个字由方块定。 */
    public static final int MAX_TEXT = 8;

    public static final Codec<Inscription> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.optionalFieldOf("text", "").forGetter(Inscription::text),
            Codec.STRING.optionalFieldOf("signature", "").forGetter(Inscription::signature),
            Identifier.CODEC.optionalFieldOf("font", DEFAULT_FONT).forGetter(Inscription::font),
            InkColor.CODEC.optionalFieldOf("color", InkColor.GOLD).forGetter(Inscription::color),
            ReadingDirection.CODEC.optionalFieldOf("direction", ReadingDirection.RIGHT_TO_LEFT)
                    .forGetter(Inscription::direction),
            Codec.INT.optionalFieldOf("scale", FULL_SCALE).forGetter(Inscription::scale)
    ).apply(fields, Inscription::new));

    public Inscription {
        text = clean(text, MAX_TEXT);
        signature = clean(signature, MAX_SIGNATURE);
        scale = Math.clamp(scale, MIN_SCALE, FULL_SCALE);
    }

    public static Inscription blank(InkColor color, ReadingDirection direction) {
        return new Inscription("", "", DEFAULT_FONT, color, direction, FULL_SCALE);
    }

    public boolean isBlank() {
        return text.isEmpty() && signature.isEmpty();
    }

    public Inscription withText(String value) {
        return new Inscription(value, signature, font, color, direction, scale);
    }

    /** 按这种匾能写的字数截短；不能落款的去掉落款。 */
    public Inscription limitedTo(int characters, boolean signed) {
        return new Inscription(clean(text, characters), signed ? signature : "", font, color, direction, scale);
    }

    /** 去掉空白、控制符和颜色符号，按字（不是按 char）截短。 */
    public static String clean(String raw, int characters) {
        return raw.codePoints()
                .filter(point -> !Character.isWhitespace(point) && !Character.isSpaceChar(point)
                        && Character.isDefined(point) && !Character.isISOControl(point)
                        && Character.getType(point) != Character.SURROGATE
                        && Character.getType(point) != Character.FORMAT && point != '§')
                .limit(characters)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }
}
