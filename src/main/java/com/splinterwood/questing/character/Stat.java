package com.splinterwood.questing.character;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** the fourteen stats. 5 is an ordinary person; StatEffects says what each point does. */
public enum Stat implements StringRepresentable {
    HEALTH, DEFENSE, SPEED, ENDURANCE, STATUS_IMMUNITY, WILLPOWER, MIND,
    STRENGTH, DEXTERITY, PSYCO_NETIC, OCCULT, LUCK, CHARISMA, ALCHEMY;

    public static final int AVERAGE = 5, MAX = 50;
    public static final Codec<Stat> CODEC = StringRepresentable.fromEnum(Stat::values);

    /** body stats first, then attack and skill stats */
    public boolean body() { return ordinal() <= MIND.ordinal(); }
    public Component label() { return Component.translatable("stat.splinterwood_questing." + getSerializedName()); }
    public Component about() { return Component.translatable("stat.splinterwood_questing." + getSerializedName() + ".about"); }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
