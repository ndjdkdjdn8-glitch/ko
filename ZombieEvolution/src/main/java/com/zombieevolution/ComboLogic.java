package com.zombieevolution;

/** Combo recognition with no Minecraft types, so it can be tested on its own. */
public final class ComboLogic {
    /** Longest sequences first so that a long combo is not swallowed by a shorter one. */
    public static final String[] COMBOS = {"QQQQH", "QQQH", "QCH", "GTH", "JJJ", "CWH", "QHK", "WH", "DQ", "BQ"};

    private ComboLogic() {}

    /** Appends a key, keeping only as many as the longest combo needs. */
    public static String push(String keys, char key) {
        String next = keys + key;
        return next.length() > 5 ? next.substring(next.length() - 5) : next;
    }

    /** Index of the combo that the keys end with, or -1. */
    public static int match(String keys) {
        for (int i = 0; i < COMBOS.length; i++) {
            if (keys.endsWith(COMBOS[i])) return i;
        }
        return -1;
    }
}
