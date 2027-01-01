package com.splinterwood.questing.money;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.net.Packets;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** the money you carry, counted in the lowest coin. Anything that pays or charges goes through add() and pay(). */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Purse {
    private static final long FULL = 1_000_000_000_000_000L;

    public static long has(ServerPlayer p, Currency c) { return CharacterData.of(p).money.getOrDefault(c, 0L); }

    public static void add(ServerPlayer p, Currency c, long amount) {
        CharacterData d = CharacterData.of(p);
        d.money.put(c, Math.clamp(has(p, c) + amount, 0, FULL));
        Packets.sync(p, d);
    }

    /** false, and nothing taken, if there isn't enough */
    public static boolean pay(ServerPlayer p, Currency c, long amount) {
        if (amount < 0 || has(p, c) < amount) return false;
        add(p, c, -amount);
        return true;
    }

    /** false if it isn't a coin */
    static boolean putIn(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof CoinItem coin)) return false;
        p.displayClientMessage(Component.translatable("message.splinterwood_questing.coins", stack.getCount(), stack.getHoverName()), true);
        add(p, coin.currency, stack.getCount() * coin.coin.worth());
        stack.setCount(0);
        jingle(p);
        return true;
    }

    public static void putAllIn(ServerPlayer p, Currency c) {
        long sum = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!(stack.getItem() instanceof CoinItem coin) || coin.currency != c) continue;
            sum += stack.getCount() * coin.coin.worth();
            p.getInventory().setItem(i, ItemStack.EMPTY);
        }
        if (sum == 0) return;
        add(p, c, sum);
        jingle(p);
    }

    /** coins to hold in your hand; bigger ones are changed into smaller ones as needed */
    public static void takeOut(ServerPlayer p, Currency c, Currency.Coin coin, int count) {
        if (c == null || coin == null || count < 1 || count > 99 || !p.isAlive() || !pay(p, c, count * coin.worth())) return;
        ItemStack stack = new ItemStack(SplinterwoodQuesting.COINS.get(c).get(coin).get(), count);
        p.getInventory().add(stack);
        if (!stack.isEmpty()) add(p, c, stack.getCount() * coin.worth()); // no room for these
        jingle(p);
    }

    private static void jingle(ServerPlayer p) { p.level().playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5F, 1.7F + p.getRandom().nextFloat() * 0.2F); }

    /** coins lying on the ground go straight into the purse */
    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getItemEntity().hasPickUpDelay() || !(e.getItemEntity().getItem().getItem() instanceof CoinItem)) return;
        e.setCanPickup(TriState.FALSE);
        p.take(e.getItemEntity(), e.getItemEntity().getItem().getCount());
        putIn(p, e.getItemEntity().getItem().copy());
        e.getItemEntity().discard();
    }

    private Purse() {}
}
