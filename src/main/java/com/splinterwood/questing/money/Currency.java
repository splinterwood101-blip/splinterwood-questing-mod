package com.splinterwood.questing.money;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

import java.util.Locale;

/** each dimension has its own money. A new one needs a line here, a texture for each coin, and its names. */
public enum Currency implements StringRepresentable {
    EARTHEN_PLAINS(Level.OVERWORLD);

    /** the coins, lowest first. Each is worth RATE of the one before. */
    public enum Coin {
        COPPER, SILVER, GOLD, AMBER;
        /** in copper */
        public long worth() { long w = 1; for (int i = 0; i < ordinal(); i++) w *= RATE; return w; }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public static Coin byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
    }

    public static final int RATE = 500;
    public static final Codec<Currency> CODEC = StringRepresentable.fromEnum(Currency::values);

    /** where it's used */
    public final ResourceKey<Level> dimension;
    Currency(ResourceKey<Level> dimension) { this.dimension = dimension; }

    /** the money people use here; the plains' money where there's none of its own yet */
    public static Currency of(Level level) {
        for (Currency c : values()) if (c.dimension == level.dimension()) return c;
        return EARTHEN_PLAINS;
    }

    /** how many of this coin you see when an amount (in copper) is shown as few coins as possible */
    public static long shown(long amount, Coin coin) { return coin == Coin.AMBER ? amount / coin.worth() : amount / coin.worth() % RATE; }

    public Component label() { return Component.translatable("currency.splinterwood_questing." + getSerializedName()); }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public static Currency byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
}
