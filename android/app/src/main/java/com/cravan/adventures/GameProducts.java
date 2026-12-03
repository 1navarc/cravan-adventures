package com.cravan.adventures;

/** Stable Play product IDs. A remote catalog cannot make a paid game free. */
public final class GameProducts {
    public static final String[] PAID_GAMES = {"moon-rescue", "paper-peak"};
    private GameProducts() { }
    public static boolean free(String id) { return "golden-crane".equals(id); }
    public static String product(String id) {
        if ("moon-rescue".equals(id)) return "moon_rescue_unlock";
        if ("paper-peak".equals(id)) return "paper_peak_unlock";
        return null;
    }
    public static String game(String product) {
        for (String id : PAID_GAMES) if (product(id).equals(product)) return id;
        return null;
    }
    public static String title(String id) {
        return "moon-rescue".equals(id) ? "Moon Rescue" : "paper-peak".equals(id) ? "Paper Peak" : "The Temple of the Golden Crane";
    }
}
