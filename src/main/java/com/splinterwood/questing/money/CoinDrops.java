package com.splinterwood.questing.money;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** coins that fall when something dies. The numbers to tune are at the top. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class CoinDrops {
    /** dying drops this much of your purse where you fell. Amber never drops. */
    private static final double DEATH = 0.25;
    /** how often a monster has coins, and how many copper for each heart it has (from half to one and a half times this) */
    private static final double CHANCE = 0.6, PER_HEART = 0.5;

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        LivingEntity who = e.getEntity();
        if (who instanceof ServerPlayer p) died(p, e);
        else if (who instanceof Enemy && e.isRecentlyHit()) {
            RandomSource r = who.getRandom();
            if (r.nextDouble() < CHANCE) drop(e, Currency.of(who.level()), Math.round(who.getMaxHealth() / 2 * PER_HEART * (0.5 + r.nextDouble())));
        }
    }

    private static void died(ServerPlayer p, LivingDropsEvent e) {
        if (p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        // amber carried as items slips into the purse instead of falling
        e.getDrops().removeIf(i -> i.getItem().getItem() instanceof CoinItem c && c.coin == Currency.Coin.AMBER && Purse.putIn(p, i.getItem()));
        boolean any = false;
        for (Currency c : Currency.values()) {
            long lost = (long) (Purse.has(p, c) % Currency.Coin.AMBER.worth() * DEATH);
            if (lost == 0 || !Purse.pay(p, c, lost)) continue;
            drop(e, c, lost);
            any = true;
        }
        if (any) p.sendSystemMessage(Component.translatable("message.splinterwood_questing.dropped_coins", Math.round(DEATH * 100)));
    }

    /** as few coins as possible, in stacks */
    private static void drop(LivingDropsEvent e, Currency c, long amount) {
        LivingEntity at = e.getEntity();
        for (Currency.Coin coin : Currency.Coin.values()) for (long n = Currency.shown(amount, coin); n > 0; n -= 99) {
            ItemEntity item = new ItemEntity(at.level(), at.getX(), at.getY() + 0.3, at.getZ(), new ItemStack(SplinterwoodQuesting.COINS.get(c).get(coin).get(), (int) Math.min(n, 99)));
            item.setDefaultPickUpDelay();
            e.getDrops().add(item);
        }
    }

    private CoinDrops() {}
}
