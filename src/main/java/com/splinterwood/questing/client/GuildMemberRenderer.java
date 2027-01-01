package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.npc.GuildMember;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/** one body, with the hair colored in on top */
final class GuildMemberRenderer extends MobRenderer<GuildMember, GuildMemberRenderer.Model> {
    private static final ResourceLocation[] BODY = {npc("guild_member_male"), npc("guild_member_female")}, HAIR = {npc("guild_member_male_hair"), npc("guild_member_female_hair")};
    /** the main hair color is this bright in the picture (MAIN in tools/export_npcs.py) */
    private static final float MAIN = 224 / 255F;

    static ResourceLocation npc(String name) { return SplinterwoodQuesting.id("textures/entity/npc/" + name + ".png"); }

    GuildMemberRenderer(EntityRendererProvider.Context c) {
        super(c, new Model(c.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, GuildMember m, float walk, float speed, float partial, float age, float yaw, float pitch) {
                if (!m.isInvisible()) renderColoredCutoutModel(getParentModel(), HAIR[m.isFemale() ? 1 : 0], pose, buffers, light, m, tint(m.hair().color));
            }
        });
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(c.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(c.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), c.getModelManager()));
        addLayer(new ItemInHandLayer<>(this, c.getItemInHandRenderer()));
    }

    private static int tint(int color) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) out = out << 8 | Math.min(255, Math.round((color >> shift & 255) / MAIN));
        return out;
    }

    /** the hiring screen writes the name itself */
    @Override protected boolean shouldShowName(GuildMember m) { return !(Minecraft.getInstance().screen instanceof MemberScreen) && super.shouldShowName(m); }
    @Override public ResourceLocation getTextureLocation(GuildMember m) { return BODY[m.isFemale() ? 1 : 0]; }
    @Override protected void scale(GuildMember m, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); } // the size of a player

    static final class Model extends PlayerModel<GuildMember> {
        private float partial;

        Model(ModelPart root) { super(root, false); }

        @Override
        public void prepareMobModel(GuildMember m, float walk, float speed, float partial) {
            super.prepareMobModel(m, walk, speed, partial);
            this.partial = partial;
        }

        @Override
        public void setupAnim(GuildMember m, float walk, float speed, float age, float yaw, float pitch) {
            riding = m.isSeated();
            rightArmPose = m.getMainHandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
            leftArmPose = m.getOffhandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
            hat.visible = m.getItemBySlot(EquipmentSlot.HEAD).isEmpty(); // long hair would poke through the helmet
            super.setupAnim(m, walk, riding ? 0 : speed, age, yaw, pitch); // nobody walks while sitting
            float up = m.handUp(partial);
            if (up > 0) {
                up = up * up * (3 - 2 * up);
                boolean drink = m.doing() == GuildMember.Doing.DRINKING;
                rightArm.xRot = Mth.lerp(up, rightArm.xRot, head.xRot * 0.5F - 1.75F + Mth.sin(age * (drink ? 0.15F : 0.6F)) * (drink ? 0.06F : 0.09F));
                rightArm.yRot = Mth.lerp(up, rightArm.yRot, head.yRot * 0.5F - 0.5F);
                rightArm.zRot = Mth.lerp(up, rightArm.zRot, 0);
                if (drink) head.xRot -= 0.2F * up;
            }
            hat.copyFrom(head);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
