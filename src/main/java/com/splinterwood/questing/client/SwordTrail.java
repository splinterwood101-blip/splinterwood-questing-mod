package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.WeaponKind;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** the faint streak behind the blade. It follows the animation itself, so it's smooth at any frame rate. */
final class SwordTrail {
    /** how long the streak lasts (ticks), how see-through it is at its brightest, and its color */
    private static final float LENGTH = 2.6F, STRENGTH = 0.7F;
    private static final int RED = 226, GREEN = 236, BLUE = 255;
    private static final int PIECES = 14;
    /** two points on each weapon, seen from the arm's joint (pixels): partway up, and the tip */
    private static final Vector3f[] SWORD = {new Vector3f(1.00F, -9.71F, -7.18F), new Vector3f(1.00F, -11.02F, -14.64F)};
    private static final Vector3f[] SPEAR = {new Vector3f(1.00F, -9.20F, -14.35F), new Vector3f(1.00F, -9.95F, -19.90F)};
    private static final Vector3f[] MACE = {new Vector3f(0.62F, -8.36F, -5.39F), new Vector3f(0.62F, -7.70F, -11.72F)};
    private static final Vector3f[] TRIDENT = {new Vector3f(1.00F, -7.85F, -6.71F), new Vector3f(1.00F, -8.45F, -13.40F)};

    /** draws in the animation's own space (pixels, y up) */
    static void draw(PoseStack pose, MultiBufferSource buffers, Pose.Anim anim, Moves move, float age) {
        float start = Math.max(age - LENGTH, move.streakFrom), end = Math.min(age, move.streakTo);
        if (anim == null || end - start < 0.02F) return;
        Vector3f[] on = WeaponKind.SPEAR.combo.contains(move) ? SPEAR : WeaponKind.TRIDENT.combo.contains(move) ? TRIDENT : WeaponKind.MACE.combo.contains(move) ? MACE : SWORD;
        Matrix4f m = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads()); // plain see-through color, both sides
        Vector3f inner = null, tip = null;
        float fade = 0;
        for (int i = 0; i <= PIECES; i++) {
            float t = Mth.lerp(i / (float) PIECES, start, end), f = 1 - (age - t) / LENGTH;
            Vector3f a = point(anim, t, on[0]), b = point(anim, t, on[1]);
            if (inner != null) {
                vertex(out, m, inner, fade * fade * 0.15F);
                vertex(out, m, tip, fade * fade);
                vertex(out, m, b, f * f);
                vertex(out, m, a, f * f * 0.15F);
            }
            inner = a;
            tip = b;
            fade = f;
        }
    }

    private static Vector3f point(Pose.Anim anim, float t, Vector3f onBlade) {
        Pose arm = anim.at("right", t), sword = anim.at("sword", t);
        return arm.turn().transform(sword.turn().transform(new Vector3f(onBlade)).add(sword.at())).add(arm.at());
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float alpha) {
        out.addVertex(m, p.x / 16, p.y / 16, p.z / 16).setColor(RED, GREEN, BLUE, (int) (255 * STRENGTH * alpha));
    }

    /** third person */
    static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float walk, float walkSpeed, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible()) return;
            pose.pushPose();
            pose.translate(0, 1.5F, 0); // player models are upside down, measured from the neck
            pose.scale(-1, -1, 1);
            SwordWrist.trail(p, pose, buffers, partial);
            pose.popPose();
        }
    }

    private SwordTrail() {}
}
