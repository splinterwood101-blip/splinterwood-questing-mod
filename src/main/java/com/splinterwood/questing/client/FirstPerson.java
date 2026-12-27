package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.EnumMap;
import java.util.Map;

/** how the shield and sword move in your own view. Everything is an offset from where Minecraft normally holds an item. */
final class FirstPerson {
    /** seconds, outward, up, toward you, pitch, yaw, roll (blocks and degrees) */
    private static final Map<Moves, float[][]> KEYS = new EnumMap<>(Moves.class);
    static {
        KEYS.put(Moves.SHIELD_PARRY, new float[][]{{0, 0, 0, 0, 0, 0, 0}, {0.06F, -0.06F, -0.02F, 0.08F, 0, -10F, -4F}, {0.15F, 0.42F, 0.1F, -0.14F, -6F, 46F, 14F}, {0.24F, 0.44F, 0.09F, -0.12F, -6F, 48F, 14F}, {0.45F, 0, 0, 0, 0, 0, 0}});
        KEYS.put(Moves.SHIELD_BASH, new float[][]{{0, 0, 0, 0, 0, 0, 0}, {0.1F, 0.06F, -0.06F, 0.2F, 8F, 8F, 0}, {0.2F, -0.12F, 0.05F, -0.42F, -10F, -4F, 0}, {0.32F, -0.1F, 0.04F, -0.36F, -8F, -4F, 0}, {0.55F, 0, 0, 0, 0, 0, 0}});
        KEYS.put(Moves.SWORD_COMBO_1, new float[][]{{0, 0, 0, 0, 0, 0, 0}, {0.11F, 0.12F, 0.32F, 0.02F, 14F, -24F, -34F}, {0.2F, -0.42F, 0.06F, -0.2F, -42F, 30F, 46F}, {0.27F, -1F, -0.18F, -0.1F, -60F, 62F, 78F}, {0.36F, -1.05F, -0.3F, -0.05F, -60F, 66F, 80F}, {0.5F, 0, 0, 0, 0, 0, 0}});
        KEYS.put(Moves.SWORD_COMBO_2, new float[][]{{0, 0, 0, 0, 0, 0, 0}, {0.1F, -0.98F, 0.02F, -0.05F, -50F, 60F, 70F}, {0.19F, -0.45F, 0.12F, -0.25F, -70F, 0, 30F}, {0.27F, 0.2F, 0.08F, -0.12F, -70F, -50F, -30F}, {0.36F, 0.34F, 0, 0, -60F, -60F, -40F}, {0.5F, 0, 0, 0, 0, 0, 0}});
        KEYS.put(Moves.SWORD_COMBO_3, new float[][]{{0, 0, 0, 0, 0, 0, 0}, {0.18F, -0.14F, 0.5F, 0.12F, 44F, 0, 6F}, {0.27F, -0.3F, 0.05F, -0.32F, -60F, 6F, 10F}, {0.33F, -0.3F, -0.22F, -0.3F, -88F, 6F, 10F}, {0.44F, -0.3F, -0.24F, -0.26F, -86F, 6F, 10F}, {0.65F, 0, 0, 0, 0, 0, 0}});
    }
    /** the shield held up, in the same six numbers */
    private static final float[] BLOCK = {-0.34F, 0.13F, -0.02F, 4F, -16F, 0};
    private static final float[] STILL = new float[6];

    private static Moves move;
    private static int age;
    private static float raised, raisedBefore;

    static void start(Moves m) { move = m; age = 0; }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { move = null; raised = raisedBefore = 0; return; }
        if (mc.isPaused()) return;
        raisedBefore = raised;
        raised = Mth.clamp(raised + (ShieldCombat.blocking(mc.player) ? 0.4F : -0.25F), 0, 1);
        if (move != null && ++age / 20F > length()) move = null;
    }

    private static float length() { float[][] k = KEYS.get(move); return k[k.length - 1][0]; }
    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    private static float[] now(float partial) {
        float[][] keys = KEYS.get(move);
        float t = (age + partial) / 20F;
        for (int i = 1; i < keys.length; i++) {
            float[] a = keys[i - 1], b = keys[i];
            if (t > b[0]) continue;
            float f = smooth(Mth.clamp((t - a[0]) / (b[0] - a[0]), 0, 1));
            float[] out = new float[6];
            for (int n = 0; n < 6; n++) out[n] = Mth.lerp(f, a[n + 1], b[n + 1]);
            return out;
        }
        return STILL;
    }

    private static void place(PoseStack pose, HumanoidArm arm, float[] p, float equip) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * (0.56F + p[0]), -0.52F + p[1] - 0.6F * equip, -0.72F + p[2]);
        pose.mulPose(Axis.XP.rotationDegrees(p[3]));
        pose.mulPose(Axis.YP.rotationDegrees(side * p[4]));
        pose.mulPose(Axis.ZP.rotationDegrees(side * p[5]));
    }

    static final IClientItemExtensions SHIELD = new IClientItemExtensions() {
        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
            boolean up = !player.isUsingItem() || player.getUseItem() == stack;
            float r = up ? smooth(Mth.lerp(partial, raisedBefore, raised)) : 0;
            float[] extra = move != null && !move.sword() && up ? now(partial) : STILL, p = new float[6];
            for (int i = 0; i < 6; i++) p[i] = BLOCK[i] * r + extra[i];
            place(pose, arm, p, equip * (1 - r));
            return true;
        }
    };

    static final IClientItemExtensions SWORD = new IClientItemExtensions() {
        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
            if (move == null || !move.sword() || arm != player.getMainArm()) return false; // Minecraft's own
            // Minecraft lowers the sword until it's ready again: ease into that at the end of the swing
            float left = Mth.clamp((length() - (age + partial) / 20F) / 0.15F, 0, 1);
            place(pose, arm, now(partial), equip * (1 - smooth(left)));
            return true;
        }
    };

    private FirstPerson() {}
}
