package com.splinterwood.questing.character;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** a piece of an armor set with its own shape: assets/splinterwood_questing/armor/(set).json, made by tools/export_armor.py */
public class ClassArmorItem extends ArmorItem {
    public final String set;
    private final ResourceLocation texture;

    /** lasts: how long it holds; iron armor is 15 */
    public ClassArmorItem(String set, Holder<ArmorMaterial> material, Type type, int lasts, Item.Properties p) {
        super(material, type, p.durability(type.getDurability(lasts)));
        this.set = set;
        this.texture = SplinterwoodQuesting.id("textures/models/armor/" + set + "_armor.png");
    }

    @Override public ResourceLocation getArmorTexture(ItemStack stack, Entity wearer, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) { return texture; }
}
