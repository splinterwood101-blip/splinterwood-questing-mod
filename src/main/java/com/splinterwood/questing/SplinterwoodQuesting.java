package com.splinterwood.questing;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.ExtraLoot;
import com.splinterwood.questing.combat.ShortShieldItem;
import com.splinterwood.questing.combat.StaggeredEffect;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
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
    public static final DeferredHolder<MobEffect, StaggeredEffect> STAGGERED = EFFECTS.register("staggered", StaggeredEffect::new);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID))
            .icon(() -> SHORT_SHIELD.get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
            .build());

    public SplinterwoodQuesting(IEventBus bus) {
        ITEMS.register(bus);
        EFFECTS.register(bus);
        TABS.register(bus);
        CharacterData.TYPES.register(bus);
        ExtraLoot.TYPES.register(bus);
        bus.addListener(Packets::register);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
}
