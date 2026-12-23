package dev.kizuna.meridian.plaques.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.kizuna.meridian.plaques.Inscription;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 排字、缺字兜底、缩小和收字，都不用开游戏。 */
class PlaqueTextTest {
    private static final int WIDTH = 600;
    private static final int HEIGHT = 110;

    /** 只认得给定几个字的假字体，墨迹是实心方块。 */
    private record Block(String known) implements GlyphFace {
        @Override
        public boolean has(int character) {
            return known.indexOf(character) >= 0;
        }

        @Override
        public GlyphInk ink(int character, int emPixels) {
            byte[] solid = new byte[emPixels * emPixels];
            Arrays.fill(solid, (byte) 0xFF);
            return new GlyphInk(emPixels, emPixels, solid);
        }
    }

    @Test
    void rightToLeftStartsAtTheRight() {
        var spots = PlaqueLayout.text("悦来客栈", WIDTH, HEIGHT, false, true, false);
        assertEquals('悦', spots.getFirst().character());
        assertEquals(525, spots.getFirst().x(), 1e-3);
        assertEquals(75, spots.getLast().x(), 1e-3);
        var other = PlaqueLayout.text("悦来客栈", WIDTH, HEIGHT, false, false, false);
        assertEquals(75, other.getFirst().x(), 1e-3);
    }

    @Test
    void everySpotStaysInsideTheFace() {
        for (int count = 1; count <= 8; count++) {
            String text = "天地玄黄宇宙洪荒".substring(0, count);
            for (boolean column : new boolean[] {false, true}) {
                for (boolean signed : new boolean[] {false, true}) {
                    int width = column ? HEIGHT : WIDTH;
                    int height = column ? WIDTH : HEIGHT;
                    var spots = PlaqueLayout.text(text, width, height, column, true, signed);
                    assertEquals(count, spots.size());
                    for (var spot : spots) {
                        float half = spot.cell() / 2 - 1e-3F;
                        assertTrue(spot.x() >= half && spot.x() <= width - half
                                && spot.y() >= half && spot.y() <= height - half, text + " " + spot);
                    }
                }
            }
        }
    }

    @Test
    void longBoardTextWrapsIntoTwoRows() {
        var spots = PlaqueLayout.text("前方山路虎多", 192, 140, false, false, false);
        assertEquals(35, spots.get(0).y(), 1e-3);
        assertEquals(105, spots.get(3).y(), 1e-3);
        assertEquals(spots.get(0).x(), spots.get(3).x(), 1e-3);
    }

    @Test
    void signatureSitsAtTheEndOfReadingAndClearOfTheText() {
        var text = PlaqueLayout.text("济世堂", WIDTH, HEIGHT, false, true, true);
        var signature = PlaqueLayout.signature("癸卯年春", WIDTH, HEIGHT, true);
        float textEdge = text.getLast().x() - text.getLast().cell() / 2;
        for (var spot : signature) {
            assertTrue(spot.x() + spot.cell() / 2 <= textEdge, spot.toString());
            assertTrue(spot.y() + spot.cell() / 2 <= HEIGHT + 1e-3, spot.toString());
        }
        assertTrue(PlaqueLayout.signature("癸卯", WIDTH, HEIGHT, false).getFirst().x() > WIDTH / 2F);
    }

    @Test
    void missingGlyphFallsBackAndWarnsOnce() {
        List<String> warnings = new ArrayList<>();
        var chain = new GlyphChain(warnings::add);
        var kai = new Block("天地");
        var spare = new Block("天地龘");
        assertSame(kai, chain.pick("kai", '天', List.of(kai, spare)));
        assertTrue(warnings.isEmpty());
        assertSame(spare, chain.pick("kai", '龘', List.of(kai, spare)));
        assertSame(spare, chain.pick("kai", '龘', List.of(kai, spare)));
        assertEquals(1, warnings.size());
        // 字体没装上、哪里都没有的字：照样有东西可画。
        var nothing = chain.pick("gone", '囧', Arrays.asList(null, kai, spare));
        assertNotNull(nothing.ink('囧', 40));
        assertEquals(2, warnings.size());
    }

    @Test
    void inkFillsTheCellAndHalvingKeepsItsWeight() {
        var mask = InkMask.blank(WIDTH, HEIGHT);
        mask.draw(PlaqueLayout.text("天地", WIDTH, HEIGHT, false, true, false), character -> new Block("天地"), 1);
        assertEquals(0xFF, mask.at(150, HEIGHT / 2));
        assertEquals(0, mask.at(300, HEIGHT / 2));
        var half = mask.halved();
        assertEquals(WIDTH / 2, half.width());
        assertEquals(total(mask) / 4.0, total(half), total(mask) * 0.005);
    }

    private static double total(InkMask mask) {
        double sum = 0;
        for (byte value : mask.coverage()) {
            sum += value & 0xFF;
        }
        return sum;
    }

    @Test
    void textIsCleanedAndCountedByCharacter() {
        assertEquals("悦来客栈", Inscription.clean(" 悦来§\n客 栈多余", 4));
        // 𠮷 占两个 char，按一个字算，不能截成半个。
        assertEquals("𠮷𠮷", Inscription.clean("𠮷𠮷𠮷", 2));
        assertEquals("", Inscription.clean("\u3000\t\uD842", 4));
    }
}
