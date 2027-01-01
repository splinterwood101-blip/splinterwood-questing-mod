package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.splinterwood.questing.npc.Receptionist;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

final class ReceptionistRenderer extends MobRenderer<Receptionist, NpcModel> {
    private static final ResourceLocation NORMAL = GuildMemberRenderer.npc("hilda"), HAPPY = GuildMemberRenderer.npc("hilda_happy");

    ReceptionistRenderer(EntityRendererProvider.Context c) {
        super(c, new NpcModel(c.getResourceManager(), "hilda"), 0.5F);
        addLayer(new ItemInHandLayer<>(this, c.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(Receptionist e) { return e.act == Receptionist.Act.HAPPY ? HAPPY : NORMAL; }
    @Override protected void scale(Receptionist e, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }
}
