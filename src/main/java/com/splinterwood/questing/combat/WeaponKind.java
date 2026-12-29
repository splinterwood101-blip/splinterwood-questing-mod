package com.splinterwood.questing.combat;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import java.util.List;

/** the kinds of weapon that have their own moves */
public enum WeaponKind {
    //    combo                                                                           reach  close enough
    SWORD(List.of(Moves.SWORD_COMBO_1, Moves.SWORD_COMBO_2, Moves.SWORD_COMBO_3), 0.5, 1.4, "hold"),
    SPEAR(List.of(Moves.SPEAR_COMBO_1, Moves.SPEAR_COMBO_2, Moves.SPEAR_COMBO_3), 1.5, 2.4, "spear_hold"),
    TRIDENT(List.of(Moves.TRIDENT_COMBO_1, Moves.TRIDENT_COMBO_2, Moves.TRIDENT_COMBO_3), 0.8, 1.7, "trident_hold"),
    MACE(List.of(Moves.MACE_COMBO_1, Moves.MACE_COMBO_2, Moves.MACE_COMBO_3), 0.3, 1.3, "mace_hold");

    public final List<Moves> combo;
    /** how far it reaches past Minecraft's normal attack range, and the gap at which you stop stepping forward (blocks) */
    public final double extraReach, closeEnough;
    /** the first-person animation for just holding it */
    public final String hold;

    WeaponKind(List<Moves> combo, double extraReach, double closeEnough, String hold) {
        this.combo = combo;
        this.extraReach = extraReach;
        this.closeEnough = closeEnough;
        this.hold = hold;
    }

    /** null for anything without moves of its own */
    public static WeaponKind of(ItemStack stack) {
        if (stack.getItem() instanceof PoleWeaponItem p) return p.kind;
        return stack.getItem() instanceof SwordItem ? SWORD : null;
    }
}
