package com.splinterwood.questing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** turns the whole body head over heels during a dodge roll (the tucking in is the "dodge_roll" animation) */
final class Roll {
    static final int LENGTH = 9;
    private record Rolling(double since, Vec3 way) {}
    private static final Map<Integer, Rolling> ROLLING = new HashMap<>();
    private static final Set<Integer> PUSHED = new HashSet<>();

    static void start(AbstractClientPlayer p) {
        Vec3 way = p.getDeltaMovement().multiply(1, 0, 1);
        if (way.lengthSqr() < 1e-4) way = p.calculateViewVector(0, p.getYRot());
        ROLLING.put(p.getId(), new Rolling(MoveTime.of(p, 0), way.normalize()));
    }

    /** 0 to 1, or -1 when not rolling */
    private static float done(AbstractClientPlayer p, float partial) {
        Rolling r = ROLLING.get(p.getId());
        if (r == null) return -1;
        float t = (float) (MoveTime.of(p, partial) - r.since) / LENGTH;
        if (t < 1) return Math.max(t, 0);
        ROLLING.remove(p.getId());
        return -1;
    }

    static void before(RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p)) return;
        float t = done(p, e.getPartialTick());
        if (t < 0) return;
        Vec3 way = ROLLING.get(p.getId()).way;
        float turn = (1 - Mth.cos(t * Mth.PI)) / 2 * Mth.TWO_PI, tuck = Mth.sin(t * Mth.PI);
        e.getPoseStack().pushPose();
        PUSHED.add(p.getId());
        // around the middle of the curled-up body, which is close to the ground halfway through
        float middle = 0.95F - 0.35F * tuck;
        e.getPoseStack().translate(0, middle, 0);
        e.getPoseStack().mulPose(new Quaternionf().rotateAxis(turn, (float) way.z, 0, (float) -way.x));
        e.getPoseStack().translate(0, -0.95F, 0);
    }

    static void after(RenderPlayerEvent.Post e) { if (PUSHED.remove(e.getEntity().getId())) e.getPoseStack().popPose(); }

    /** in first person you only dip and lean: a full turn would make anyone sick */
    static void camera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float t = done(mc.player, (float) e.getPartialTick());
        if (t < 0) return;
        Vec3 way = ROLLING.get(mc.player.getId()).way, look = mc.player.calculateViewVector(0, mc.player.getYRot());
        float dip = Mth.sin(t * Mth.PI);
        e.setPitch(e.getPitch() + dip * 9 * (float) way.dot(look));
        e.setRoll(e.getRoll() + dip * 9 * (float) (way.z * look.x - way.x * look.z));
    }

    static void forget() { ROLLING.clear(); PUSHED.clear(); }
    private Roll() {}
}
