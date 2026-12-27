package com.splinterwood.questing.client;

import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** left-click: a sword swing, or a bash while the short shield is up */
final class FighterInput {
    /** stop swinging for this long (ticks) and the combo starts over */
    private static final int COMBO_RESET = 24;
    /** a swing's animation can't be cut off sooner than this by the next one */
    private static final int MIN_SWING = 8;
    private static int combo;
    private static long lastSwing = -1000, lastBash = -1000;
    private static final boolean BETTER_COMBAT = ModList.get().isLoaded("bettercombat");

    /** Minecraft throws clicks away while you hold a shield up, so they're picked up just before it does */
    static void beforeTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || mc.isPaused() || !ShieldCombat.blocking(p)) return;
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        long now = p.level().getGameTime();
        if (now < lastBash) lastBash = -1000; // another world, with an earlier clock
        if (!clicked || now - lastBash < ShieldCombat.BASH_REST || !FighterAnims.shieldInLeft(p)) return;
        lastBash = now;
        Vec3 look = p.calculateViewVector(0, p.getYRot());
        double push = p.onGround() ? 0.9 : 0.45;
        p.setDeltaMovement(p.getDeltaMovement().add(look.x * push, 0, look.z * push));
        PacketDistributor.sendToServer(new Packets.Start(Moves.SHIELD_BASH.ordinal()));
    }

    static void attack(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        // Better Combat plays its own swings, so ours step aside when it's installed
        if (BETTER_COMBAT || !e.isAttack() || e.getHand() != InteractionHand.MAIN_HAND || p == null) return;
        if (!(p.getMainHandItem().getItem() instanceof SwordItem) || p.getMainArm() != HumanoidArm.RIGHT) return;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
        long now = p.level().getGameTime();
        if (now < lastSwing) lastSwing = -1000;
        if (now - lastSwing < MIN_SWING) return;
        combo = now - lastSwing > COMBO_RESET ? 0 : (combo + 1) % 3;
        lastSwing = now;
        Moves move = Moves.values()[Moves.SWORD_COMBO_1.ordinal() + combo];
        FighterAnims.play(p, move);
        PacketDistributor.sendToServer(new Packets.Start(move.ordinal()));
    }

    private FighterInput() {}
}
