package dev.kizuna.meridian.plaques;

import net.minecraft.util.StringRepresentable;

/** 一块匾拆成的几格。左右按看匾的人算；字和掉落都归 MID。 */
public enum PlaquePart implements StringRepresentable {
    MID("mid"),
    LEFT("left"),
    RIGHT("right"),
    TOP("top");

    private final String name;

    PlaquePart(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
