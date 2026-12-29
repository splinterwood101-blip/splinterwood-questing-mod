package com.splinterwood.questing.character;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * every class perk, in the order they stand in their tree: two to a row, the big one at the bottom.
 * ranks: how often it can be taken, one point each (the big ones cost BIG_COST). base + step x rank is its number;
 * Perks says what that number does. A new perk needs a line here, its texts, an icon (Ui) and its effect.
 */
public enum Perk implements StringRepresentable {
    //              tree           row ranks base step
    TOUGH(Tree.SURVIVOR, 0, 5, 0, 1),            // extra hearts
    DEEP_BREATHS(Tree.SURVIVOR, 0, 4, 0, 6),     // % less stamina for skills
    DODGE_ROLL(Tree.SURVIVOR, 1, 2, 35, -10),    // stamina it costs
    BREATHER(Tree.SURVIVOR, 1, 4, 0, 1),         // hearts healed after a fight
    STEADY_SHIELD(Tree.SURVIVOR, 2, 3, 60, 8),   // % of a hit blocked
    SECOND_WIND(Tree.SURVIVOR, 2, 4, 0, 1),      // hearts healed
    NOT_TODAY(Tree.SURVIVOR, 3, 1, 0, 0),

    RIPOSTE(Tree.GLADIATOR, 0, 4, 0, 10),        // % more damage, double after a parry
    FLOW(Tree.GLADIATOR, 0, 3, 0, 5),            // stamina back for a full combo
    BLOODLUST(Tree.GLADIATOR, 1, 5, 0, 1),       // % more damage for each hit in a row
    NO_MERCY(Tree.GLADIATOR, 1, 4, 0, 8),        // % more damage to staggered enemies
    RINGING_BLOWS(Tree.GLADIATOR, 2, 3, 0, 20),  // % longer staggers
    FINISHER(Tree.GLADIATOR, 2, 3, 0, 10),       // % more damage to nearly dead enemies
    RAGE(Tree.GLADIATOR, 3, 1, 0, 0),

    HAGGLER(Tree.CHAMPION, 0, 4, 0, 3),          // % better prices
    CROWD_FAVORITE(Tree.CHAMPION, 0, 4, 0, 5),   // % more class XP
    SPOILS(Tree.CHAMPION, 1, 4, 0, 3),           // % more chance of extra monster loot
    WAR_CRY(Tree.CHAMPION, 1, 3, 5, 5),          // the most hearts an enemy can have to be scared
    LOYAL_BAND(Tree.CHAMPION, 2, 4, 0, 10),      // % more damage from allies (and half as much less to them)
    LEAD_BY_EXAMPLE(Tree.CHAMPION, 2, 3, 0, 1),  // hearts allies heal when you kill something
    CHAMPIONS_CALL(Tree.CHAMPION, 3, 1, 0, 0);

    public enum Tree {
        SURVIVOR(PlayerClass.FIGHTER), GLADIATOR(PlayerClass.FIGHTER), CHAMPION(PlayerClass.FIGHTER);

        public final PlayerClass playerClass;
        Tree(PlayerClass c) { playerClass = c; }
        public Component label() { return Component.translatable("tree.splinterwood_questing." + name().toLowerCase(Locale.ROOT)); }
    }

    /** points needed in a tree before each row opens */
    public static final int[] OPENS = {0, 5, 10, 20};
    private static final int BIG_COST = 3;
    public static final Codec<Perk> CODEC = StringRepresentable.fromEnum(Perk::values);

    public final Tree tree;
    public final int row, ranks;
    private final int base, step;

    Perk(Tree tree, int row, int ranks, int base, int step) {
        this.tree = tree;
        this.row = row;
        this.ranks = ranks;
        this.base = base;
        this.step = step;
    }

    public boolean big() { return row == OPENS.length - 1; }
    public int cost() { return big() ? BIG_COST : 1; }
    /** its number at this rank; 0 without the perk */
    public int value(int rank) { return rank <= 0 ? 0 : base + step * rank; }
    public Component label() { return Component.translatable("perk.splinterwood_questing." + getSerializedName()); }
    /** what it does, with its number written in */
    public Component about(String number) { return Component.translatable("perk.splinterwood_questing." + getSerializedName() + ".about", number); }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public static Perk byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
}
