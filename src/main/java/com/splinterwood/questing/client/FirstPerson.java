package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.combat.ShortShieldItem;
import com.splinterwood.questing.combat.WeaponKind;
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
import net.neoforged.neoforge.client.event.RenderHandEvent;

import java.util.Map;

/**
 * Your own view: draws your real arms with the sword and shield in them, moved by the animations in
 * blockbench/fighter_first_person.bbmodel. (Exported with tools/export_animations.py; F3+T reloads it in game.)
 */
final class FirstPerson {
    private static Map<String, Pose.Anim> anims = Map.of();

    /** what's playing, since when, and what it eases out of */
    private static String current = "hold";
    private static double since;
    private static Pose fromRight, fromLeft, fromSword;
    private static int fade = 1;
    private static Moves move;
    private static int sinceMove = 100;

    static void load(ResourceManager manager) { anims = Pose.load(manager, "first_person"); }

    static void start(Moves m) {
        move = m;
        sinceMove = 0;
        change(m.animation(), 2);
    }

    private static void change(String to, int ticks) {
        if (!anims.containsKey(to)) return;
        Pose right = now("right", 0), left = now("left", 0), sword = now("sword", 0);
        fromRight = right;
        fromLeft = left;
        fromSword = sword;
        current = to;
        since = time(0);
        fade = ticks;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { move = null; current = "hold"; fromRight = fromLeft = fromSword = null; since = 0; return; }
        if (mc.isPaused() || anims.isEmpty()) return;
        sinceMove++;
        if (move != null && time(0) - since >= anims.get(current).ticks()) move = null;
        if (move != null) return;
        String want = ShieldCombat.blocking(mc.player) && FighterAnims.shieldInLeft(mc.player) ? "shield_block" : FighterAnims.aiming(mc.player) ? "trident_aim" : hold(mc.player);
        if (!want.equals(current)) change(want, want.endsWith("hold") ? 5 : 3);
    }

    private static String hold(LocalPlayer p) {
        WeaponKind k = WeaponKind.of(p.getMainHandItem());
        return k == null ? "hold" : k.hold;
    }

    /** your own clock; it stands still when a hit lands */
    private static double time(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? 0 : MoveTime.of(p, partial);
    }

    private static Pose now(String part, float partial) {
        Pose.Anim a = anims.get(current);
        if (a == null) return null;
        float age = (float) (time(partial) - since);
        Pose from = switch (part) { case "right" -> fromRight; case "left" -> fromLeft; default -> fromSword; };
        return Pose.ease(from, a.at(part, age), age / fade);
    }

    /** the sword goes in the right hand and the short shield in the left; anything else is left to Minecraft */
    static void render(RenderHandEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isScoping()) return;
        HumanoidArm arm = e.getHand() == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        ItemStack stack = e.getItemStack();
        boolean right = arm == HumanoidArm.RIGHT;
        // just thrown: the empty hand still follows through
        boolean thrown = right && stack.isEmpty() && move == Moves.TRIDENT_THROW;
        if (right ? !thrown && WeaponKind.of(stack) == null || FighterInput.BETTER_COMBAT : !(stack.getItem() instanceof ShortShieldItem)) return;
        Pose at = now(right ? "right" : "left", e.getPartialTick());
        if (at == null) return;
        e.setCanceled(true);

        PoseStack pose = e.getPoseStack();
        if (right && move != null && move.swing()) SwordTrail.draw(pose, e.getMultiBufferSource(), anims.get(current), move, (float) (time(e.getPartialTick()) - since));
        pose.pushPose();
        // Minecraft lowers the hand while you switch items, but also after every hit: only the first is wanted
        float lowered = e.getEquipProgress() * (right ? Mth.clamp((sinceMove - 14) / 4F, 0, 1) : 1);
        pose.translate(at.at().x / 16, at.at().y / 16 - 0.7F * lowered, at.at().z / 16);
        // hitting a block has no animation of its own: a simple chop
        if (right && move == null) pose.mulPose(Axis.XP.rotationDegrees(-35 * Mth.sin(Mth.sqrt(e.getSwingProgress()) * Mth.PI)));
        pose.mulPose(at.turn());
        pose.mulPose(Axis.ZP.rotationDegrees(180)); // player models are upside down

        if (!p.isInvisible()) arm(pose, e.getMultiBufferSource(), e.getPackedLight(), p, right);
        if (thrown) { pose.popPose(); return; }
        if (right) now("sword", e.getPartialTick()).moveSword(pose);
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
