package com.electrifiedded.arachnid.dismember.render;

import com.electrifiedded.arachnid.dismember.SeveredLimbItem;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;

/** builtin/entity item model of the severed limb. */
public class SeveredLimbItemRenderer extends TileEntityItemStackRenderer {
    @Override
    public void renderByItem(ItemStack stack) { renderByItem(stack, 1.0F); }

    @Override
    public void renderByItem(ItemStack stack, float pt) {
        SeveredLimbRenderer.Skin sk = SeveredLimbRenderer.skin(SeveredLimbItem.owner(stack));
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5, 0.5, 0.5);
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.disableCull();
        SeveredLimbRenderer.drawLimb(sk, SeveredLimbItem.limb(stack));
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }
}
