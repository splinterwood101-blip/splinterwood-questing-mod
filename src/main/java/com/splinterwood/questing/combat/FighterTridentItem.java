package com.splinterwood.questing.combat;

import com.splinterwood.questing.character.Stamina;
import com.splinterwood.questing.client.ClientPackets;
import com.splinterwood.questing.net.Packets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** a trident you can throw. It stays where it lands: you go and get it. */
public class FighterTridentItem extends PoleWeaponItem {
    /** ticks you have to aim before it can be thrown */
    private static final int AIM = 8;
    private static final float SPEED = 2.4F;

    public FighterTridentItem(Tier tier, Item.Properties p) { super(tier, WeaponKind.TRIDENT, 3, -2.4F, 3, p); }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.SPEAR; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        // right-click belongs to the shield if there is one; sneak to throw instead
        if (player.getOffhandItem().getItem() instanceof ShieldItem && !player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        boolean enough = player instanceof ServerPlayer p ? Stamina.has(p, Stamina.THROW) : ClientPackets.enoughStamina(Stamina.THROW);
        if (!enough) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
        if (!(user instanceof ServerPlayer p) || getUseDuration(stack, user) - left < AIM || !Stamina.use(p, Stamina.THROW)) return;
        stack.hurtAndBreak(1, p, LivingEntity.getSlotForHand(p.getUsedItemHand()));
        if (stack.isEmpty()) return; // that was its last throw
        ThrownWeapon thrown = new ThrownWeapon(level, p, stack);
        thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, SPEED, 0.8F);
        if (p.hasInfiniteMaterials()) thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        level.addFreshEntity(thrown);
        level.playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 1);
        if (!p.hasInfiniteMaterials()) p.getInventory().removeItem(stack);
        Packets.show(p, Moves.TRIDENT_THROW);
        p.awardStat(Stats.ITEM_USED.get(this));
    }
}
