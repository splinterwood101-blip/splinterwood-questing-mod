package com.splinterwood.questing.money;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** a coin you can hold, store in a chest or give away. Use it to put it in your purse. */
public class CoinItem extends Item {
    public final Currency currency;
    public final Currency.Coin coin;

    public CoinItem(Currency currency, Currency.Coin coin, Item.Properties p) {
        super(p.stacksTo(99)); // the most Minecraft allows
        this.currency = currency;
        this.coin = coin;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            if (p.isShiftKeyDown()) Purse.putAllIn(p, currency);
            else Purse.putIn(p, stack);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(currency.label().copy().withStyle(ChatFormatting.GOLD));
        Currency.Coin next = Currency.Coin.byId(coin.ordinal() + 1);
        if (next != null) lines.add(Component.translatable("coin.splinterwood_questing.worth", Currency.RATE, Component.translatable("coin.splinterwood_questing." + next.id())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("coin.splinterwood_questing.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
