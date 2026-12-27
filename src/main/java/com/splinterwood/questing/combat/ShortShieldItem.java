package com.splinterwood.questing.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** a small shield: blocks only part of a hit, but raising it just in time parries, and it can bash */
public class ShortShieldItem extends ShieldItem {
    public ShortShieldItem(Item.Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) ShieldCombat.raised(player);
        return super.use(level, player, hand);
    }

    @Override
    public String getDescriptionId(ItemStack stack) { return getDescriptionId(); }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 3; i++) lines.add(Component.translatable("item.splinterwood_questing.short_shield.tip" + i).withStyle(ChatFormatting.GRAY));
    }
}
