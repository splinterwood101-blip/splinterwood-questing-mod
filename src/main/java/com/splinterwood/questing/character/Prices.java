package com.splinterwood.questing.character;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/** charisma: what villagers and wandering traders ask from you. Set just before the trades appear on screen. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Prices {
    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu menu)) return;
        double off = StatEffects.discount(CharacterData.of(p));
        for (MerchantOffer o : menu.getOffers()) {
            // villagers forget your price when you leave; wandering traders don't
            if (menu.trader instanceof WanderingTrader) o.resetSpecialPriceDiff();
            o.addToSpecialPriceDiff(-(int) Math.round(o.getBaseCostA().getCount() * off));
        }
    }
    private Prices() {}
}
