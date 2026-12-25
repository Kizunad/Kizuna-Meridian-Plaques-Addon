package dev.kizuna.meridian.plaques.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 往一张大图里排长短不一的字条：一层一层排，用完能收回，空出来的相邻两层会并回去。 */
public final class SheetPacker {
    /** 层高取整，高矮差不多的字条排进同一层。 */
    private static final int ROUND = 8;
    /** 字条比层矮这么多倍以上就另开一层，免得矮字条把高层占满。 */
    private static final int LOOSE = 2;

    public record Spot(int x, int y, int width, int height) {
    }

    private static final class Shelf {
        private final int y;
        private final int height;
        /** 空着的几段：起点到长度。 */
        private final TreeMap<Integer, Integer> gaps = new TreeMap<>();

        private Shelf(int y, int height, int width) {
            this.y = y;
            this.height = height;
            gaps.put(0, width);
        }

        private boolean isEmpty(int width) {
            return gaps.getOrDefault(0, 0) == width;
        }
    }

    private final int width;
    private final List<Shelf> shelves = new ArrayList<>();

    public SheetPacker(int width, int height) {
        this.width = width;
        shelves.add(new Shelf(0, height, width));
    }

    /** 排不下时返回 null。 */
    public Spot place(int wide, int high) {
        Shelf best = null;
        for (Shelf shelf : shelves) {
            if (shelf.height >= high && !shelf.isEmpty(width) && shelf.height <= high * LOOSE + ROUND
                    && gap(shelf, wide) != null && (best == null || shelf.height < best.height)) {
                best = shelf;
            }
        }
        if (best == null) {
            best = open(wide, high);
        }
        if (best == null) {
            return null;
        }
        // 先取出数值再删：TreeMap 删节点时会改写手里这个条目。
        int start = gap(best, wide).getKey();
        int length = best.gaps.remove(start);
        if (length > wide) {
            best.gaps.put(start + wide, length - wide);
        }
        return new Spot(start, best.y, wide, high);
    }

    private static Map.Entry<Integer, Integer> gap(Shelf shelf, int wide) {
        for (var gap : shelf.gaps.entrySet()) {
            if (gap.getValue() >= wide) {
                return gap;
            }
        }
        return null;
    }

    /** 从最矮的够高的空层上切一层下来。 */
    private Shelf open(int wide, int high) {
        int found = -1;
        for (int index = 0; index < shelves.size(); index++) {
            Shelf shelf = shelves.get(index);
            if (wide <= width && shelf.isEmpty(width) && shelf.height >= high
                    && (found < 0 || shelf.height < shelves.get(found).height)) {
                found = index;
            }
        }
        if (found < 0) {
            return null;
        }
        Shelf whole = shelves.get(found);
        int height = Math.min(whole.height, (high + ROUND - 1) / ROUND * ROUND);
        Shelf opened = new Shelf(whole.y, height, width);
        shelves.set(found, opened);
        if (whole.height > height) {
            shelves.add(found + 1, new Shelf(whole.y + height, whole.height - height, width));
        }
        return opened;
    }

    public void free(Spot spot) {
        int index = 0;
        while (shelves.get(index).y != spot.y) {
            index++;
        }
        TreeMap<Integer, Integer> gaps = shelves.get(index).gaps;
        int start = spot.x;
        int length = spot.width;
        Integer after = gaps.remove(start + length);
        if (after != null) {
            length += after;
        }
        var before = gaps.lowerEntry(start);
        if (before != null && before.getKey() + before.getValue() == start) {
            start = before.getKey();
            length += before.getValue();
        }
        gaps.put(start, length);
        if (shelves.get(index).isEmpty(width)) {
            join(index);
            if (index > 0) {
                join(index - 1);
            }
        }
    }

    /** 这一层和下一层都空就并成一层。 */
    private void join(int index) {
        if (index + 1 < shelves.size() && shelves.get(index).isEmpty(width) && shelves.get(index + 1).isEmpty(width)) {
            Shelf upper = shelves.get(index);
            Shelf lower = shelves.remove(index + 1);
            shelves.set(index, new Shelf(upper.y, upper.height + lower.height, width));
        }
    }

    public boolean isEmpty() {
        return shelves.size() == 1 && shelves.getFirst().isEmpty(width);
    }
}
