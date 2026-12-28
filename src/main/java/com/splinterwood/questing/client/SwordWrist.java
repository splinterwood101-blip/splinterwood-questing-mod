package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.splinterwood.questing.combat.Moves;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import java.util.HashMap;
import java.util.Map;

/** third person: bends the sword in the hand during a swing (the "Sword Wrist" part in Blockbench) */
public final class SwordWrist {
    private record Playing(Moves move, String anim, double since, Pose from, int fade) {}
    private static Map<String, Pose.Anim> anims = Map.of();
    private static final Map<Integer, Playing> PLAYING = new HashMap<>();

    static void load(ResourceManager manager) { anims = Pose.load(manager, "sword_wrist"); }

    /** follows FighterAnims: the same animation, the same easing */
    static void change(AbstractClientPlayer p, Moves move, String anim, int fade) {
        PLAYING.put(p.getId(), new Playing(move, anim, MoveTime.of(p, 0), now(p, 0), fade));
    }

    static void forget(java.util.function.IntPredicate gone) { PLAYING.keySet().removeIf(gone::test); }

    private static Pose now(AbstractClientPlayer p, float partial) {
        Playing w = PLAYING.get(p.getId());
        if (w == null) return Pose.NONE;
        float age = (float) (MoveTime.of(p, partial) - w.since);
        Pose.Anim a = w.anim == null ? null : anims.get(w.anim);
        return Pose.ease(w.from, a == null ? Pose.NONE : a.at("sword", age), age / w.fade);
    }

    /** called by ItemInHandLayerMixin, just before Minecraft puts the item in the right hand */
    public static void apply(AbstractClientPlayer p, ItemStack stack, PoseStack pose) {
        if (!PLAYING.containsKey(p.getId()) || !(stack.getItem() instanceof SwordItem)) return;
        now(p, MoveTime.partial()).moveSword(pose);
    }

    static void trail(AbstractClientPlayer p, PoseStack pose, MultiBufferSource buffers, float partial) {
        Playing w = PLAYING.get(p.getId());
        if (w == null || w.move == null || !w.move.sword() || !(p.getMainHandItem().getItem() instanceof SwordItem)) return;
        SwordTrail.draw(pose, buffers, anims.get(w.anim), w.move, (float) (MoveTime.of(p, partial) - w.since));
    }

    private SwordWrist() {}
}
