package com.splinterwood.questing.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.combat.ShortShieldItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Your own view: draws your real arms with the sword and shield in them, moved by the animations in
 * blockbench/fighter_first_person.bbmodel. (Exported with tools/export_animations.py; F3+T reloads it in game.)
 */
final class FirstPerson {
    private static final ResourceLocation FILE = SplinterwoodQuesting.id("first_person/fighter.json");

    /** one arm at one moment, seen from the camera (pixels) */
    private record Pose(Vector3f at, Quaternionf turn) {
        Pose toward(Pose b, float f) {
            return f <= 0 ? this : f >= 1 ? b : new Pose(new Vector3f(at).lerp(b.at, f), new Quaternionf(turn).slerp(b.turn, f));
        }
    }
    private record Anim(boolean loop, float rate, Pose[] right, Pose[] left) {
        float ticks() { return (right.length - 1) / rate * 20; }
        Pose at(HumanoidArm arm, float ticks) {
            Pose[] p = arm == HumanoidArm.RIGHT ? right : left;
            float f = ticks / 20 * rate, end = p.length - 1;
            f = loop ? f % end : Math.min(f, end);
            int i = Math.min((int) f, p.length - 2);
            return p[i].toward(p[i + 1], f - i);
        }
    }
    private static Map<String, Anim> anims = Map.of();

    /** what's playing, since when, and what it eases out of */
    private static String current = "hold";
    private static int age;
    private static Pose fromRight, fromLeft;
    private static int fade = 1;
    private static Moves move;
    private static int sinceMove = 100;

    static void load(ResourceManager manager) {
        Map<String, Anim> out = new HashMap<>();
        try (Reader r = manager.getResourceOrThrow(FILE).openAsReader()) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            float rate = o.get("frames_per_second").getAsFloat();
            o.getAsJsonObject("animations").entrySet().forEach(e -> {
                JsonObject a = e.getValue().getAsJsonObject();
                out.put(e.getKey(), new Anim(a.get("loop").getAsBoolean(), rate, poses(a.getAsJsonArray("right")), poses(a.getAsJsonArray("left"))));
            });
        } catch (Exception e) {
            LogUtils.getLogger().error("Couldn't load the first-person animations", e);
        }
        anims = out;
    }

    private static Pose[] poses(JsonArray a) {
        Pose[] out = new Pose[a.size()];
        for (int i = 0; i < out.length; i++) {
            JsonArray f = a.get(i).getAsJsonArray();
            float[] v = new float[7];
            for (int n = 0; n < 7; n++) v[n] = f.get(n).getAsFloat();
            out[i] = new Pose(new Vector3f(v[0], v[1], v[2]), new Quaternionf(v[3], v[4], v[5], v[6]).normalize());
        }
        return out;
    }

    static void start(Moves m) {
        move = m;
        sinceMove = 0;
        change(m.animation(), 2);
    }

    private static void change(String to, int ticks) {
        if (!anims.containsKey(to)) return;
        fromRight = now(HumanoidArm.RIGHT, 0);
        fromLeft = now(HumanoidArm.LEFT, 0);
        current = to;
        age = 0;
        fade = ticks;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { move = null; current = "hold"; fromRight = fromLeft = null; age = 0; return; }
        if (mc.isPaused() || anims.isEmpty()) return;
        age++;
        sinceMove++;
        if (move != null && age >= anims.get(current).ticks()) move = null;
        if (move != null) return;
        String want = ShieldCombat.blocking(mc.player) && FighterAnims.shieldInLeft(mc.player) ? "shield_block" : "hold";
        if (!want.equals(current)) change(want, want.equals("hold") ? 5 : 3);
    }

    private static Pose now(HumanoidArm arm, float partial) {
        Anim a = anims.get(current);
        if (a == null) return null;
        Pose p = a.at(arm, age + partial), from = arm == HumanoidArm.RIGHT ? fromRight : fromLeft;
        float f = (age + partial) / fade;
        return from == null || f >= 1 ? p : from.toward(p, f * f * (3 - 2 * f));
    }

    /** the sword goes in the right hand and the short shield in the left; anything else is left to Minecraft */
    static void render(RenderHandEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isScoping()) return;
        HumanoidArm arm = e.getHand() == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        ItemStack stack = e.getItemStack();
        boolean right = arm == HumanoidArm.RIGHT;
        if (right ? !(stack.getItem() instanceof SwordItem) || FighterInput.BETTER_COMBAT : !(stack.getItem() instanceof ShortShieldItem)) return;
        Pose at = now(arm, e.getPartialTick());
        if (at == null) return;
        e.setCanceled(true);

        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        // Minecraft lowers the hand while you switch items, but also after every hit: only the first is wanted
        float lowered = e.getEquipProgress() * (right ? Mth.clamp((sinceMove - 14) / 4F, 0, 1) : 1);
        pose.translate(at.at.x / 16, at.at.y / 16 - 0.7F * lowered, at.at.z / 16);
        // hitting a block has no animation of its own: a simple chop
        if (right && move == null) pose.mulPose(Axis.XP.rotationDegrees(-35 * Mth.sin(Mth.sqrt(e.getSwingProgress()) * Mth.PI)));
        pose.mulPose(at.turn);
        pose.mulPose(Axis.ZP.rotationDegrees(180)); // player models are upside down

        if (!p.isInvisible()) arm(pose, e.getMultiBufferSource(), e.getPackedLight(), p, right);
        // the same steps Minecraft takes to put an item in a player's hand
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate((right ? 1 : -1) / 16F, 0.125F, -0.625F);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, stack,
                right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, !right, pose, e.getMultiBufferSource(), e.getPackedLight());
        pose.popPose();
    }

    private static void arm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, boolean right) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        PlayerModel<AbstractClientPlayer> m = r.getModel();
        ResourceLocation skin = p.getSkin().texture();
        part(right ? m.rightArm : m.leftArm, pose, buffers, RenderType.entitySolid(skin), light);
        part(right ? m.rightSleeve : m.leftSleeve, pose, buffers, RenderType.entityTranslucent(skin), light);
    }

    private static void part(ModelPart part, PoseStack pose, MultiBufferSource buffers, RenderType type, int light) {
        PartPose was = part.storePose();
        boolean shown = part.visible;
        part.loadPose(PartPose.ZERO);
        part.xScale = part.yScale = part.zScale = 1;
        part.visible = true;
        part.render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
        part.loadPose(was);
        part.visible = shown;
    }

    private FirstPerson() {}
}
