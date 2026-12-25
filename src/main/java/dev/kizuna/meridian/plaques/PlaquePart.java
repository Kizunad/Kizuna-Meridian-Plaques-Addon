package dev.kizuna.meridian.plaques;

import net.minecraft.util.StringRepresentable;

/** 一块匾拆成的几格。左右按看匾的人算；字和掉落都归 MID。 */
public enum PlaquePart implements StringRepresentable {
    MID("mid"),
    LEFT("left"),
    RIGHT("right"),
    TOP("top"),
    /** 往上叠的第二、三、四格。 */
    UP1("up1"),
    UP2("up2"),
    UP3("up3"),
    TOP_LEFT("top_left"),
    TOP_RIGHT("top_right");

    private final String name;

    PlaquePart(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
