package com.splinterwood.questing;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.ExtraLoot;
import com.splinterwood.questing.combat.FighterTridentItem;
import com.splinterwood.questing.combat.PoleWeaponItem;
import com.splinterwood.questing.combat.ShortShieldItem;
import com.splinterwood.questing.combat.StaggeredEffect;
import com.splinterwood.questing.combat.ThrownWeapon;
import com.splinterwood.questing.combat.WeaponKind;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SplinterwoodQuesting.ID)
public final class SplinterwoodQuesting {
    public static final String ID = "splinterwood_questing";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredItem<ShortShieldItem> SHORT_SHIELD = ITEMS.registerItem("short_shield", ShortShieldItem::new, new Item.Properties().durability(250));
    /** spears hit a little softer than swords, because they reach further */
    private static DeferredItem<PoleWeaponItem> spear(String material, Tier tier) {
        return ITEMS.registerItem(material + "_spear", p -> new PoleWeaponItem(tier, WeaponKind.SPEAR, 2, -2.4F, 1, p), new Item.Properties());
    }
    private static DeferredItem<FighterTridentItem> trident(String material, Tier tier) {
        return ITEMS.registerItem(material + "_trident", p -> new FighterTridentItem(tier, p), new Item.Properties());
    }
    public static final DeferredItem<PoleWeaponItem> WOODEN_SPEAR = spear("wooden", Tiers.WOOD), STONE_SPEAR = spear("stone", Tiers.STONE),
            IRON_SPEAR = spear("iron", Tiers.IRON), GOLDEN_SPEAR = spear("golden", Tiers.GOLD), DIAMOND_SPEAR = spear("diamond", Tiers.DIAMOND);
    public static final DeferredItem<FighterTridentItem> WOODEN_TRIDENT = trident("wooden", Tiers.WOOD), STONE_TRIDENT = trident("stone", Tiers.STONE),
            IRON_TRIDENT = trident("iron", Tiers.IRON), GOLDEN_TRIDENT = trident("golden", Tiers.GOLD), DIAMOND_TRIDENT = trident("diamond", Tiers.DIAMOND);

    /** slow and heavy: hits harder than a sword, about three quarters as often */
    private static DeferredItem<PoleWeaponItem> mace(String material, Tier tier) {
        return ITEMS.registerItem(material + "_mace", p -> new PoleWeaponItem(tier, WeaponKind.MACE, 4, -2.8F, 1, p), new Item.Properties());
    }
    public static final DeferredItem<PoleWeaponItem> WOODEN_MACE = mace("wooden", Tiers.WOOD), STONE_MACE = mace("stone", Tiers.STONE),
            IRON_MACE = mace("iron", Tiers.IRON), GOLDEN_MACE = mace("golden", Tiers.GOLD), DIAMOND_MACE = mace("diamond", Tiers.DIAMOND);

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWeapon>> THROWN_TRIDENT = ENTITIES.register("thrown_trident", () -> EntityType.Builder
            .<ThrownWeapon>of(ThrownWeapon::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build("thrown_trident"));

    public static final DeferredHolder<MobEffect, StaggeredEffect> STAGGERED = EFFECTS.register("staggered", StaggeredEffect::new);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID))
            .icon(() -> SHORT_SHIELD.get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
            .build());

    public SplinterwoodQuesting(IEventBus bus) {
        ITEMS.register(bus);
        EFFECTS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        CharacterData.TYPES.register(bus);
        ExtraLoot.TYPES.register(bus);
        bus.addListener(Packets::register);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
}
