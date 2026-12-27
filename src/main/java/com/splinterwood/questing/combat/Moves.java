package com.splinterwood.questing.combat;

import java.util.Locale;

/** the one-off moves; each has an animation of the same name in blockbench/fighter_player_animations.bbmodel */
public enum Moves {
    SHIELD_PARRY, SHIELD_BASH, SWORD_COMBO_1, SWORD_COMBO_2, SWORD_COMBO_3;

    public String animation() { return name().toLowerCase(Locale.ROOT); }
    public boolean sword() { return ordinal() >= SWORD_COMBO_1.ordinal(); }
    public static Moves byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
}
