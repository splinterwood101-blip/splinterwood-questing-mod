package com.splinterwood.questing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.splinterwood.questing.combat.ThrownWeapon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

/** draws the trident's own model, prongs first */
final class ThrownWeaponRenderer extends EntityRenderer<ThrownWeapon> {
    private final ItemRenderer items;

    ThrownWeaponRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }

    @Override
    public void render(ThrownWeapon e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        // just out of your own hand it would fill the screen
        if (e.tickCount < 2 && entityRenderDispatcher.distanceToSqr(e) < 12) return;
        pose.pushPose();
        // now +x is the way it flies
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, e.yRotO, e.getYRot()) - 90));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, e.xRotO, e.getXRot())));
        // the model points up and to the left: turn that to +x, with the entity itself near the prongs
        pose.mulPose(Axis.ZP.rotationDegrees(-135));
        pose.translate(-(2 - 8) / 16F, -(14 - 8) / 16F, -(7.5F - 8) / 16F);
        items.renderStatic(e.shown(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(ThrownWeapon e) { return InventoryMenu.BLOCK_ATLAS; }
}
