package com.splinterwood.questing.money;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** a coin you can hold, store in a chest or give away. Use it to put it in your purse, or sneak and use it on a block to make a pile. */
public class CoinItem extends Item {
    public final Currency currency;
    public final Currency.Coin coin;

    public CoinItem(Currency currency, Currency.Coin coin, Item.Properties p) {
        super(p.stacksTo(99)); // the most Minecraft allows
        this.currency = currency;
        this.coin = coin;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        // sneaking skips the pile's own click, so pour here too
        BlockState clicked = level.getBlockState(context.getClickedPos());
        if (clicked.getBlock() instanceof CoinPileBlock pile && pile.pour(level, context.getClickedPos(), clicked, player, context.getItemInHand())) return InteractionResult.sidedSuccess(level.isClientSide);
        BlockPlaceContext place = new BlockPlaceContext(context);
        BlockPos pos = place.getClickedPos();
        ItemStack stack = context.getItemInHand();
        BlockState state = SplinterwoodQuesting.PILES.get(currency).get(coin).get().defaultBlockState().setValue(CoinPileBlock.COINS, Math.min(CoinPileBlock.MOST, stack.getCount()));
        if (!place.canPlace() || !state.canSurvive(level, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state);
            stack.consume(state.getValue(CoinPileBlock.COINS), player);
            CoinPileBlock.clink(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        lines.add(Component.translatable("coin.splinterwood_questing.pile").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("coin.splinterwood_questing.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
