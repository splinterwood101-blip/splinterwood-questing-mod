package com.splinterwood.questing.client;

import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.character.Stamina;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.combat.SwordCombat;
import com.splinterwood.questing.combat.WeaponKind;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** left-click: a sword swing, or a bash while the short shield is up */
final class FighterInput {
    /** wait this long (ticks) after a swing could follow, and the combo starts over */
    private static final int COMBO_RESET = 14;
    /** a click this many ticks too early still counts: the swing starts as soon as it can */
    private static final int EARLY = 6;
    /** the step forward: how far away an enemy can be to pull you in */
    private static final double STEP_FROM = 4.5;

    private static int combo = 2;
    private static WeaponKind kind = WeaponKind.SWORD;
    private static long ready, wanted = -1000, step = -1000, lastBash = -1000, lastRoll = -1000;
    static final boolean BETTER_COMBAT = ModList.get().isLoaded("bettercombat");

    static void beforeTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        long now = MoveTime.ticks();
        if (now == step) stepForward(p);
        if (mc.screen != null) return;
        Skills.tick(p);
        if (!ShieldCombat.blocking(p)) {
            if (now <= wanted && now >= ready && canSwing(p)) swing(p);
            return;
        }
        wanted = -1000;
        // Minecraft throws clicks away while you hold a shield up, so they're picked up just before it does
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        if (!clicked || now - lastBash < ShieldCombat.BASH_REST || !FighterAnims.shieldInLeft(p)) return;
        if (!ClientCharacter.enough(Stamina.BASH)) return;
        lastBash = now;
        push(p, p.calculateViewVector(0, p.getYRot()), p.onGround() ? 0.9 : 0.45);
        PacketDistributor.sendToServer(new Packets.Start(Moves.SHIELD_BASH.ordinal()));
    }

    private static boolean canSwing(LocalPlayer p) {
        // Better Combat plays its own swings, so ours step aside when it's installed
        return !BETTER_COMBAT && !p.isSpectator() && !p.isUsingItem() && p.getMainArm() == HumanoidArm.RIGHT && WeaponKind.of(p.getMainHandItem()) != null;
    }

    static void attack(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !e.isAttack() || e.getHand() != InteractionHand.MAIN_HAND || !canSwing(p)) return;
        // aiming at a block breaks it, unless a monster is right in front of you
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK && enemy(p, p.entityInteractionRange() + WeaponKind.of(p.getMainHandItem()).extraReach) == null) return;
        e.setCanceled(true); // no instant hit: the server deals it when the blade arrives
        e.setSwingHand(false);
        long now = MoveTime.ticks();
        if (now >= ready) swing(p);
        else if (ready - now <= EARLY) wanted = now + EARLY;
    }

    /** which swing comes next, if it follows right now */
    static void next(Moves move) {
        kind = WeaponKind.of(Minecraft.getInstance().player.getMainHandItem());
        combo = (kind.combo.indexOf(move) + 2) % 3;
        ready = MoveTime.ticks();
    }

    static void swing(LocalPlayer p) {
        long now = MoveTime.ticks();
        WeaponKind held = WeaponKind.of(p.getMainHandItem());
        combo = held != kind || now > ready + COMBO_RESET ? 0 : (combo + 1) % 3;
        kind = held;
        Moves move = kind.combo.get(combo);
        ready = now + Math.max(8, Math.round(p.getCurrentItemAttackStrengthDelay() * move.pace));
        wanted = -1000;
        step = now + move.hit - 2;
        p.resetAttackStrengthTicker();
        FighterAnims.play(p, move);
        PacketDistributor.sendToServer(new Packets.Start(move.ordinal()));
    }

    /** a quick roll the way you're walking (or backwards). For a moment, blows go right past you. */
    static void roll(LocalPlayer p, float cost) {
        long now = MoveTime.ticks();
        if (now - lastRoll < Roll.LENGTH + 1 || !p.onGround() || p.isPassenger() || p.isInWater() || p.isSleeping() || !ClientCharacter.enough(cost)) return;
        lastRoll = now;
        if (p.isUsingItem()) Minecraft.getInstance().gameMode.releaseUsingItem(p);
        Vec3 way = Skills.rollWay(p);
        p.setDeltaMovement(way.x * 1.15, p.getDeltaMovement().y, way.z * 1.15);
        ready = Math.max(ready, now + Roll.LENGTH); // it cuts a swing short, and you can't swing while rolling
        wanted = step = -1000;
        FighterAnims.play(p, Moves.DODGE_ROLL);
        PacketDistributor.sendToServer(new Packets.UseSkill(Perk.DODGE_ROLL.ordinal()));
    }

    /** the monster nearest to where you look (or whatever you're aiming at) */
    private static Entity enemy(LocalPlayer p, double reach) {
        if (Minecraft.getInstance().hitResult instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity) return h.getEntity();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Entity best = null;
        double aim = 0;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(reach), e -> e instanceof Enemy && e.isAlive() && e.isPickable())) {
            double a = e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
            if (a > aim && SwordCombat.inSwing(eye, look, e, reach, 0.5) && p.hasLineOfSight(e)) { best = e; aim = a; }
        }
        return best;
    }

    /** toward the enemy, or the way you look if you're walking forward; never while sneaking, in the air, or off an edge */
    private static void stepForward(LocalPlayer p) {
        if (!p.onGround() || p.isShiftKeyDown() || p.isPassenger() || !canSwing(p)) return;
        double push = kind.combo.get(combo).step;
        Vec3 way = p.calculateViewVector(0, p.getYRot());
        Entity e = enemy(p, STEP_FROM);
        if (e != null) {
            Vec3 to = new Vec3(e.getX() - p.getX(), 0, e.getZ() - p.getZ());
            double gap = to.length() - e.getBbWidth() / 2 - kind.closeEnough;
            if (gap <= 0) return;
            way = to.normalize();
            push = Math.min(push, gap * 0.45); // ground friction: a push of 0.45 carries you about 1 block
        } else if (p.zza <= 0) return;
        if (p.level().noCollision(p, p.getBoundingBox().move(way.x * 0.9, -1.6, way.z * 0.9))) return;
        push(p, way, push);
    }

    private static void push(LocalPlayer p, Vec3 way, double push) {
        p.setDeltaMovement(p.getDeltaMovement().add(way.x * push, 0, way.z * push));
    }

    private FighterInput() {}
}
