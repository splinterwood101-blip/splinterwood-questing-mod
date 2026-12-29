package com.splinterwood.questing.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;

/** a spear, a trident or a mace; wears down and hurts like a sword of the same material */
public class PoleWeaponItem extends TieredItem {
    public final WeaponKind kind;
    private final int tips;

    public PoleWeaponItem(Tier tier, WeaponKind kind, int damage, float speed, int tips, Item.Properties p) {
        super(tier, p.attributes(SwordItem.createAttributes(tier, damage, speed)));
        this.kind = kind;
        this.tips = tips;
    }

    @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) { return !player.isCreative(); }
    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { return true; }
    @Override public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND); }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= tips; i++)
            lines.add(Component.translatable("item.splinterwood_questing." + kind.name().toLowerCase(Locale.ROOT) + ".tip" + i).withStyle(ChatFormatting.GRAY));
    }
}
