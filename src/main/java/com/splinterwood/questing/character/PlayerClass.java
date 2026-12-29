package com.splinterwood.questing.character;

import com.mojang.serialization.Codec;
import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public enum PlayerClass implements StringRepresentable {
    //      health defense speed endurance immunity willpower mind | strength dexterity psyco-netic occult luck charisma alchemy
    FIGHTER(new int[]{7, 6, 5, 6, 6, 4, 3, 7, 6, 3, 3, 4, 4, 3},
            // anything added here reaches existing characters too
            List.of(() -> Items.IRON_SWORD, SplinterwoodQuesting.SHORT_SHIELD::get, SplinterwoodQuesting.IRON_SPEAR::get, SplinterwoodQuesting.IRON_TRIDENT::get, SplinterwoodQuesting.IRON_MACE::get,
                    SplinterwoodQuesting.ROOKIE_HELMET::get, SplinterwoodQuesting.ROOKIE_CHESTPLATE::get, SplinterwoodQuesting.ROOKIE_LEGGINGS::get, SplinterwoodQuesting.ROOKIE_BOOTS::get));

    public static final Codec<PlayerClass> CODEC = StringRepresentable.fromEnum(PlayerClass::values);
    private final int[] start;
    private final List<Supplier<? extends Item>> gear;
    /** killing with these earns this class's XP: data/splinterwood_questing/tags/item/(class)_weapons.json */
    public final TagKey<Item> weapons;

    PlayerClass(int[] start, List<Supplier<? extends Item>> gear) {
        this.start = start;
        this.gear = gear;
        this.weapons = TagKey.create(Registries.ITEM, SplinterwoodQuesting.id(getSerializedName() + "_weapons"));
    }

    public int start(Stat s) { return start[s.ordinal()]; }
    public List<Item> gear() { return gear.stream().<Item>map(Supplier::get).toList(); }
    public Component label() { return Component.translatable("class.splinterwood_questing." + getSerializedName()); }
    public Component motto() { return Component.translatable("class.splinterwood_questing." + getSerializedName() + ".motto"); }
    public Component lore() { return Component.translatable("class.splinterwood_questing." + getSerializedName() + ".lore"); }
    public static PlayerClass byId(int i) { return i >= 0 && i < values().length ? values()[i] : null; }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
