package com.cravan.adventures;

/** Decides where the touch controls go. No Android classes, so it can be tested on any computer. */
final class ControlLayout {
    private ControlLayout() { }

    /** True when a 16:9 game keeps at least 85% of its full-height size after giving a column to the controls. */
    static boolean beside(int width, int height, int column) {
        return (width - column) * 9L * 100 >= height * 16L * 85;
    }
}
