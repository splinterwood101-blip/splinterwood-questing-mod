package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.SwordItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = SplinterwoodQuesting.ID, dist = Dist.CLIENT)
public final class ClientSetup {
    public ClientSetup(IEventBus bus) {
        FighterAnims.init();
        bus.addListener(ClientSetup::extensions);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> FighterInput.beforeTick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> { FighterAnims.tick(); FirstPerson.tick(); });
        NeoForge.EVENT_BUS.addListener(FighterInput::attack);
    }

    private static void extensions(RegisterClientExtensionsEvent e) {
        e.registerItem(FirstPerson.SHIELD, SplinterwoodQuesting.SHORT_SHIELD.get());
        // Minecraft's own swords (another mod's might set up their own look, and two would crash the game)
        BuiltInRegistries.ITEM.forEach(i -> { if (i instanceof SwordItem && BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft") && !e.isItemRegistered(i)) e.registerItem(FirstPerson.SWORD, i); });
    }
}
