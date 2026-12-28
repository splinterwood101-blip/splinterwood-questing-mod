package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.splinterwood.questing.combat.Moves;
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
    private static final float LENGTH = 2.6F, STRENGTH = 0.55F;
    private static final int RED = 226, GREEN = 236, BLUE = 255;
    private static final int PIECES = 14;
    /** two points on the blade, seen from the arm's joint (pixels): a bit past the middle, and the tip */
    private static final Vector3f INNER = new Vector3f(1.00F, -9.71F, -7.18F), TIP = new Vector3f(1.00F, -11.02F, -14.64F);

    /** when the blade is really cutting (ticks into the move) */
    private static float from(Moves m) { return m == Moves.SWORD_COMBO_3 ? 4.0F : m == Moves.SWORD_COMBO_2 ? 2.4F : 2.8F; }
    private static float to(Moves m) { return m == Moves.SWORD_COMBO_3 ? 7.6F : 6.4F; }

    /** draws in the animation's own space (pixels, y up) */
    static void draw(PoseStack pose, MultiBufferSource buffers, Pose.Anim anim, Moves move, float age) {
        float start = Math.max(age - LENGTH, from(move)), end = Math.min(age, to(move));
        if (anim == null || end - start < 0.02F) return;
        Matrix4f m = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads()); // plain see-through color, both sides
        Vector3f inner = null, tip = null;
        float fade = 0;
        for (int i = 0; i <= PIECES; i++) {
            float t = Mth.lerp(i / (float) PIECES, start, end), f = 1 - (age - t) / LENGTH;
            Vector3f a = point(anim, t, INNER), b = point(anim, t, TIP);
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
