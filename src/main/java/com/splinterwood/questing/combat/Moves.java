package com.splinterwood.questing.combat;

import java.util.Locale;

/**
 * the one-off moves; each has an animation of the same name in the blockbench/ folder. All times are in ticks (20 a second).
 * hit: from the click until the damage. contact: when the weapon is on the target in the animation, where it freezes for
 * `pause` when it lands. width: how wide it hits, as the cosine of the angle to each side. pace: how long until the next
 * swing, compared with the weapon's attack speed. step: the push forward. from/to: when the weapon leaves a streak.
 */
public enum Moves {
    SHIELD_PARRY, SHIELD_BASH,
    //            hit contact pause width  pace  step   from  to
    SWORD_COMBO_1(4, 4.2, 2, 0.35, 0.8F, 0.26, 2.8F, 6.4F),
    SWORD_COMBO_2(4, 4.0, 2, 0.35, 0.8F, 0.26, 2.4F, 6.4F),
    SWORD_COMBO_3(6, 5.7, 3, 0.75, 1.1F, 0.40, 4.0F, 7.6F),
    SPEAR_COMBO_1(4, 4.0, 2, 0.90, 0.8F, 0.26, 0, 0),
    SPEAR_COMBO_2(4, 4.0, 2, 0.90, 0.8F, 0.26, 0, 0),
    SPEAR_COMBO_3(5, 4.9, 2, 0.20, 1.1F, 0.20, 3.2F, 7.4F),
    TRIDENT_COMBO_1(4, 4.0, 2, 0.85, 0.8F, 0.26, 0, 0),
    TRIDENT_COMBO_2(4, 4.0, 2, 0.85, 0.8F, 0.26, 0, 0),
    TRIDENT_COMBO_3(5, 4.8, 3, 0.70, 1.1F, 0.32, 3.4F, 7.2F),
    MACE_COMBO_1(6, 6.0, 3, 0.45, 0.9F, 0.30, 4.6F, 7.4F),
    MACE_COMBO_2(6, 5.6, 3, 0.25, 0.9F, 0.24, 3.8F, 7.4F),
    MACE_COMBO_3(9, 9.0, 4, 0.60, 1.25F, 0.40, 7.0F, 9.6F),
    TRIDENT_THROW, DODGE_ROLL;

    public final int hit, pause;
    public final double contact, width, step;
    public final float pace, streakFrom, streakTo;

    Moves() { this(0, 0, 0, 1, 1, 0, 0, 0); }
    Moves(int hit, double contact, int pause, double width, float pace, double step, float streakFrom, float streakTo) {
        this.hit = hit; this.contact = contact; this.pause = pause; this.width = width;
        this.pace = pace; this.step = step; this.streakFrom = streakFrom; this.streakTo = streakTo;
    }

    public String animation() { return name().toLowerCase(Locale.ROOT); }
    /** a weapon swing or thrust, as opposed to a shield move or a throw */
    public boolean swing() { return hit > 0; }
    public static Moves byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
}
