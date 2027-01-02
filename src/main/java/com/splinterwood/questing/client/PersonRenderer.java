package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.splinterwood.questing.npc.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

final class PersonRenderer<T extends Person> extends MobRenderer<T, NpcModel<T>> {
    private final ResourceLocation normal, happy;

    /** smiles: there's a second picture, (name)_happy */
    PersonRenderer(EntityRendererProvider.Context c, String name, boolean smiles) {
        super(c, new NpcModel<>(c.getResourceManager(), name), 0.5F);
        normal = GuildMemberRenderer.npc(name);
        happy = smiles ? GuildMemberRenderer.npc(name + "_happy") : normal;
        addLayer(new ItemInHandLayer<>(this, c.getItemInHandRenderer()));
    }

    /** not in their own picture while you talk to them */
    @Override protected boolean shouldShowName(T e) { return !(Minecraft.getInstance().screen instanceof PersonScreen) && super.shouldShowName(e); }
    @Override public ResourceLocation getTextureLocation(T e) { return e.act.happy() ? happy : normal; }
    @Override protected void scale(T e, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }
}
