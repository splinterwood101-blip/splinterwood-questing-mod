package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.combat.WeaponKind;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Plays the Blockbench animations on players, as seen from outside: a move plays once, then eases back to holding the
 * shield up (if it's still up) or to normal. What you see in first person is FirstPerson.
 */
public final class FighterAnims {
    private static final ResourceLocation LAYER = SplinterwoodQuesting.id("fighter");
    private static final int FADE_IN = 2, FADE_OUT = 4;

    /** what a player is doing: the move, when it started and when it's over (on the player's own clock) */
    private record Doing(Moves move, double start, double end) {}
    private static final Map<Integer, Doing> DOING = new HashMap<>();
    /** what is playing now; a move carries its start time, so doing it again restarts it */
    private static final Map<Integer, String> PLAYING = new HashMap<>();

    /** when each player last went back to normal */
    private static final Map<Integer, Double> RESTING = new HashMap<>();

    static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1000, player -> {
            PlayerAnimationController c = new PlayerAnimationController(player, (controller, state, setter) -> PlayState.STOP);
            c.addModifierLast(new ClockModifier(player));
            c.setFirstPersonMode(FirstPersonMode.DISABLED);
            return c;
        });
    }

    static void play(AbstractClientPlayer p, Moves move) {
        double now = MoveTime.of(p, 0);
        Animation a = PlayerAnimResources.getAnimation(SplinterwoodQuesting.id(move.animation()));
        DOING.put(p.getId(), new Doing(move, now, now + (a == null ? 10 : (int) Math.ceil(a.length()))));
        if (move == Moves.DODGE_ROLL) Roll.start(p);
        if (p == Minecraft.getInstance().player) FirstPerson.start(move);
        update(p, now);
    }

    static void tick() {
        var level = Minecraft.getInstance().level;
        if (level == null) { DOING.clear(); PLAYING.clear(); RESTING.clear(); SwordWrist.forget(id -> true); MoveTime.forget(id -> true); return; }
        for (AbstractClientPlayer p : level.players()) update(p, MoveTime.of(p, 0));
        DOING.keySet().removeIf(id -> level.getEntity(id) == null);
        PLAYING.keySet().removeIf(id -> level.getEntity(id) == null);
        RESTING.keySet().removeIf(id -> level.getEntity(id) == null);
        SwordWrist.forget(id -> level.getEntity(id) == null);
        MoveTime.forget(id -> level.getEntity(id) == null);
    }

    /** the hit landed: this player's swing stands still for a moment, with the blade on the target */
    static void pause(AbstractClientPlayer p, int ticks) {
        Doing d = DOING.get(p.getId());
        if (d != null && d.move.swing()) MoveTime.pause(p, d.start + d.move.contact, ticks);
    }

    /** for testing: how far (ticks) the arms are ahead of the sword; NaN when no move is playing */
    static double drift(AbstractClientPlayer p) {
        Doing d = DOING.get(p.getId());
        if (d == null || !(PlayerAnimationAccess.getPlayerAnimationLayer(p, LAYER) instanceof PlayerAnimationController c)) return Double.NaN;
        return c.getAnimationTicks() - (MoveTime.of(p, MoveTime.partial()) - d.start);
    }

    /** holding a trident back, ready to throw */
    static boolean aiming(AbstractClientPlayer p) {
        return p.isUsingItem() && p.getUsedItemHand() == InteractionHand.MAIN_HAND && p.getMainArm() == HumanoidArm.RIGHT && WeaponKind.of(p.getUseItem()) == WeaponKind.TRIDENT;
    }

    /** the animations are made for a sword in the right hand and the shield in the left */
    static boolean shieldInLeft(AbstractClientPlayer p) {
        HumanoidArm arm = p.getUsedItemHand() == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        return arm == HumanoidArm.LEFT;
    }

    private static void update(AbstractClientPlayer p, double now) {
        int id = p.getId();
        Doing d = DOING.get(id);
        if (d != null && now >= d.end) { DOING.remove(id); d = null; }
        String anim = d != null ? d.move.animation() : ShieldCombat.blocking(p) && shieldInLeft(p) ? "shield_block" : aiming(p) ? "trident_aim" : null;
        String key = d != null ? anim + "@" + d.start : anim;
        if (Objects.equals(key, PLAYING.get(id))) return;
        if (!(PlayerAnimationAccess.getPlayerAnimationLayer(p, LAYER) instanceof PlayerAnimationController c)) return;
        for (int i = 0; i < c.getModifierCount(); i++) if (c.getModifier(i) instanceof ClockModifier m) m.restart();
        // standing normally again: nothing of the last move may be left to ease in from
        if (!PLAYING.containsKey(id) && now - RESTING.getOrDefault(id, -100.0) >= FADE_OUT) {
            c.stop();
            c.removeModifierIf(m -> m instanceof AbstractFadeModifier);
        }
        var fade = AbstractFadeModifier.standardFadeIn(d != null ? FADE_IN : FADE_OUT, EasingType.EASE_IN_OUT_SINE);
        // "relax" is an empty animation: without one the library stops at once and the arms snap back instead of easing
        if (!c.replaceAnimationWithFade(fade, SplinterwoodQuesting.id(anim == null ? "relax" : anim))) return;
        if (key == null) { PLAYING.remove(id); RESTING.put(id, now); } else PLAYING.put(id, key);
        SwordWrist.change(p, d == null ? null : d.move, anim, d != null ? FADE_IN : FADE_OUT);
    }

    private FighterAnims() {}
}
