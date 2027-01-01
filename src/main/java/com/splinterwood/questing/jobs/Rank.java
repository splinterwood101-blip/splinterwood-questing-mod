package com.splinterwood.questing.jobs;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** how far you've come in the guild, named after the coins. Also how hard a job is. */
public enum Rank implements StringRepresentable {
    // rank points needed, points and class XP a job of this rank gives, its usual pay in copper, how far a delivery goes, color
    COPPER(0, 1, 60, 350, 400, 0xFFD98258), SILVER(8, 2, 150, 900, 900, 0xFFC8D0D9), GOLD(24, 4, 350, 2500, 1600, 0xFFF5CB58), AMBER(60, 8, 800, 7000, 2600, 0xFFFBA63A);

    public static final Codec<Rank> CODEC = StringRepresentable.fromEnum(Rank::values);

    public final int needs, points, xp, pay, far, color;
    Rank(int needs, int points, int xp, int pay, int far, int color) { this.needs = needs; this.points = points; this.xp = xp; this.pay = pay; this.far = far; this.color = color; }

    public static Rank at(int points) {
        Rank r = COPPER;
        for (Rank x : values()) if (points >= x.needs) r = x;
        return r;
    }
    /** null at the top */
    public Rank next() { return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null; }
    public Component label() { return Component.translatable("coin.splinterwood_questing." + getSerializedName()); }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
