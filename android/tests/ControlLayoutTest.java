package com.cravan.adventures;

public class ControlLayoutTest {
    static void check(boolean expected, int w, int h) {
        if (ControlLayout.beside(w, h, 168) != expected) throw new AssertionError(w + "x" + h);
    }
    public static void main(String[] args) {
        check(true, 800, 360); check(true, 740, 360); check(true, 915, 412);   // current phones, with and without a cutout
        check(false, 640, 360); check(false, 568, 320);                         // 16:9 phones: the picture would get too small
        System.out.println("PASS control layout");
    }
}
