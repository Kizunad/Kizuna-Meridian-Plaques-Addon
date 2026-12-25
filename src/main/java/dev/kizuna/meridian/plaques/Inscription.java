package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Collectors;
import net.minecraft.resources.Identifier;

/**
 * 匾上写的东西。字体只记名字，客户端没有这种字体时用后备字体，存档不受影响。
 *
 * @param scale 字号，占满格的百分比
 * @param body 碑文，换行就是另起一列；只有石碑用
 */
public record Inscription(String text, String signature, Identifier font, InkColor color,
                          ReadingDirection direction, int scale, String body) {
    public static final Identifier DEFAULT_FONT = PlaquesMod.id("kai");
    public static final int FULL_SCALE = 100;
    public static final int MIN_SCALE = 40;
    public static final int MAX_SIGNATURE = 8;
    /** 各种匾里最多的字数；具体哪种匾能写几个字由方块定。 */
    public static final int MAX_TEXT = 9;
    public static final int MAX_BODY = 120;
    public static final int MAX_BODY_COLUMNS = 10;

    public static final Codec<Inscription> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.optionalFieldOf("text", "").forGetter(Inscription::text),
            Codec.STRING.optionalFieldOf("signature", "").forGetter(Inscription::signature),
            Identifier.CODEC.optionalFieldOf("font", DEFAULT_FONT).forGetter(Inscription::font),
            InkColor.CODEC.optionalFieldOf("color", InkColor.GOLD).forGetter(Inscription::color),
            ReadingDirection.CODEC.optionalFieldOf("direction", ReadingDirection.RIGHT_TO_LEFT)
                    .forGetter(Inscription::direction),
            Codec.INT.optionalFieldOf("scale", FULL_SCALE).forGetter(Inscription::scale),
            Codec.STRING.optionalFieldOf("body", "").forGetter(Inscription::body)
    ).apply(fields, Inscription::new));

    public Inscription {
        text = clean(text, MAX_TEXT);
        signature = clean(signature, MAX_SIGNATURE);
        scale = Math.clamp(scale, MIN_SCALE, FULL_SCALE);
        body = cleanBody(body);
    }

    public Inscription(String text, String signature, Identifier font, InkColor color, ReadingDirection direction,
            int scale) {
        this(text, signature, font, color, direction, scale, "");
    }

    public static Inscription blank(InkColor color, ReadingDirection direction) {
        return new Inscription("", "", DEFAULT_FONT, color, direction, FULL_SCALE);
    }

    public boolean isBlank() {
        return text.isEmpty() && signature.isEmpty() && body.isEmpty();
    }

    public Inscription withText(String value) {
        return new Inscription(value, signature, font, color, direction, scale, body);
    }

    public Inscription withSignature(String value) {
        return new Inscription(text, value, font, color, direction, scale, body);
    }

    public Inscription withBody(String value) {
        return new Inscription(text, signature, font, color, direction, scale, value);
    }

    public Inscription withFont(Identifier value) {
        return new Inscription(text, signature, value, color, direction, scale, body);
    }

    public Inscription withColor(InkColor value) {
        return new Inscription(text, signature, font, value, direction, scale, body);
    }

    public Inscription withDirection(ReadingDirection value) {
        return new Inscription(text, signature, font, color, value, scale, body);
    }

    public Inscription withScale(int value) {
        return new Inscription(text, signature, font, color, direction, value, body);
    }

    /** 按这种匾能写的字数截短；不能落款、不能刻碑文的去掉那一样。 */
    public Inscription limitedTo(int characters, boolean signed, boolean engraved) {
        return new Inscription(clean(text, characters), signed ? signature : "", font, color, direction, scale,
                engraved ? body : "");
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

    /** 每列各自清理，空列去掉，总字数不超过上限。 */
    private static String cleanBody(String raw) {
        int[] left = {MAX_BODY};
        return raw.lines().map(line -> {
            String kept = clean(line, left[0]);
            left[0] -= kept.codePointCount(0, kept.length());
            return kept;
        }).filter(line -> !line.isEmpty()).limit(MAX_BODY_COLUMNS).collect(Collectors.joining("\n"));
    }
}
