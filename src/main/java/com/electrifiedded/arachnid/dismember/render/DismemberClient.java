package com.electrifiedded.arachnid.dismember.render;

import com.electrifiedded.arachnid.dismember.Dismemberment;
import com.electrifiedded.arachnid.limbs.ClientLimbs;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MovementInput;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/** Client side of lost limbs: hidden model parts/armor/held items, hop or crawl input, stump drips. */
public final class DismemberClient {
    static final int BLOOD = Block.getStateId(Blocks.REDSTONE_BLOCK.getDefaultState());

    /** swap the player renderers' armor + held item layers for limb-aware ones (init, after the skin map exists) */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers() {
        for (RenderPlayer pr : Minecraft.getMinecraft().getRenderManager().getSkinMap().values()) {
            List<LayerRenderer> layers;
            try {
                layers = ObfuscationReflectionHelper.getPrivateValue(RenderLivingBase.class, pr, "field_177097_h");
            } catch (Exception ex) {
                continue;
            }
            for (int i = 0; i < layers.size(); i++) {
                LayerRenderer l = layers.get(i);
                if (l.getClass() == LayerBipedArmor.class) layers.set(i, new ArmorLayer(pr));
                else if (l.getClass() == LayerHeldItem.class) layers.set(i, new ItemLayer(pr));
            }
        }
    }

    static void hide(ModelPlayer m, int mask, boolean h) {
        if ((mask & 1) != 0) { m.bipedLeftArm.isHidden = h; m.bipedLeftArmwear.isHidden = h; }
        if ((mask & 2) != 0) { m.bipedRightArm.isHidden = h; m.bipedRightArmwear.isHidden = h; }
        if ((mask & 4) != 0) { m.bipedLeftLeg.isHidden = h; m.bipedLeftLegwear.isHidden = h; }
        if ((mask & 8) != 0) { m.bipedRightLeg.isHidden = h; m.bipedRightLegwear.isHidden = h; }
    }

    @SubscribeEvent
    public void renderPlayer(RenderPlayerEvent.Pre e) {
        int m = Dismemberment.lost(e.getEntityPlayer());
        hide(e.getRenderer().getMainModel(), 15, false);
        if (m != 0) hide(e.getRenderer().getMainModel(), m, true);
    }

    @SubscribeEvent
    public void renderPlayerPost(RenderPlayerEvent.Post e) {
        hide(e.getRenderer().getMainModel(), 15, false);
    }

    @SubscribeEvent
    public void renderHand(RenderSpecificHandEvent e) {
        EntityPlayer p = Minecraft.getMinecraft().player;
        if (p != null && Dismemberment.handMissing(p, e.getHand())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void input(InputUpdateEvent e) {
        EntityPlayer p = e.getEntityPlayer();
        int legs = Dismemberment.legsLeft(p);
        if (legs == 2) return;
        MovementInput in = e.getMovementInput();
        boolean moving = Math.abs(in.moveForward) > 0.001F || Math.abs(in.moveStrafe) > 0.001F;
        if (legs == 1) {
            if (p.onGround && !p.isInWater()) {
                if (moving) in.jump = true;
                in.moveForward *= 0.25F;
                in.moveStrafe *= 0.25F;
            } else {
                in.moveForward *= 0.85F;
                in.moveStrafe *= 0.85F;
            }
        } else {
            // no crawl pose in 1.12: crawling = forced sneak (low camera) + slow, no jumping
            if (!p.isInWater()) {
                in.jump = false;
                in.sneak = true;
            }
            in.moveForward *= 0.55F;
            in.moveStrafe *= 0.55F;
        }
        p.setSprinting(false);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == TickEvent.Phase.START) {
            // no swap-hands event in 1.12: eat the key press while an arm is missing
            if (mc.player != null && (Dismemberment.missing(mc.player, 1) || Dismemberment.missing(mc.player, 2)))
                while (mc.gameSettings.keyBindSwapHands.isPressed()) {}
            return;
        }
        if (!ClientLimbs.any() || mc.world == null || mc.isGamePaused()) return;
        for (EntityPlayer p : mc.world.playerEntities) {
            int m = Dismemberment.lost(p);
            if (m == 0 || (p.ticksExisted + p.getEntityId()) % 9 != 0) continue;
            double yaw = Math.toRadians(p.renderYawOffset);
            double k = p.height / 1.8;
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            for (int bit : Dismemberment.ORDER) {
                if ((m & bit) == 0 || p.getRNG().nextFloat() > 0.6F) continue;
                boolean arm = bit == 1 || bit == 2;
                boolean left = bit == 1 || bit == 4;
                double side = (left ? -1 : 1) * (arm ? 0.36 : 0.12);
                double y = p.posY + (arm ? 1.38 : 0.72) * k;
                mc.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, p.posX + rx * side, y, p.posZ + rz * side, 0.0, -0.05, 0.0, BLOOD);
            }
        }
    }

    @SubscribeEvent
    public void logout(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) { ClientLimbs.clear(); }

    static final class ArmorLayer extends LayerBipedArmor {
        int mask;

        ArmorLayer(RenderLivingBase<?> r) { super(r); }

        @Override
        public void doRenderLayer(EntityLivingBase e, float a, float b, float c, float d, float f, float g, float h) {
            mask = e instanceof EntityPlayer ? Dismemberment.lost((EntityPlayer) e) : 0;
            try {
                super.doRenderLayer(e, a, b, c, d, f, g, h);
            } finally {
                mask = 0;
            }
        }

        @Override
        protected void setModelSlotVisible(ModelBiped m, EntityEquipmentSlot slot) {
            super.setModelSlotVisible(m, slot);
            if ((mask & 1) != 0) m.bipedLeftArm.showModel = false;
            if ((mask & 2) != 0) m.bipedRightArm.showModel = false;
            if ((mask & 4) != 0) m.bipedLeftLeg.showModel = false;
            if ((mask & 8) != 0) m.bipedRightLeg.showModel = false;
        }
    }

    static final class ItemLayer extends LayerHeldItem {
        ItemLayer(RenderLivingBase<?> r) { super(r); }

        @Override
        public void doRenderLayer(EntityLivingBase e, float a, float b, float c, float d, float f, float g, float h) {
            int m = e instanceof EntityPlayer ? Dismemberment.lost((EntityPlayer) e) : 0;
            if ((m & 3) == 0) {
                super.doRenderLayer(e, a, b, c, d, f, g, h);
                return;
            }
            boolean rightMain = e.getPrimaryHand() == EnumHandSide.RIGHT;
            ItemStack left = rightMain ? e.getHeldItemOffhand() : e.getHeldItemMainhand();
            ItemStack right = rightMain ? e.getHeldItemMainhand() : e.getHeldItemOffhand();
            GlStateManager.pushMatrix();
            if (livingEntityRenderer.getMainModel().isChild) {
                GlStateManager.translate(0.0F, 0.75F, 0.0F);
                GlStateManager.scale(0.5F, 0.5F, 0.5F);
            }
            if ((m & 2) == 0) item(e, right, ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, EnumHandSide.RIGHT);
            if ((m & 1) == 0) item(e, left, ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND, EnumHandSide.LEFT);
            GlStateManager.popMatrix();
        }

        void item(EntityLivingBase e, ItemStack s, ItemCameraTransforms.TransformType t, EnumHandSide side) {
            if (s.isEmpty()) return;
            GlStateManager.pushMatrix();
            if (e.isSneaking()) GlStateManager.translate(0.0F, 0.2F, 0.0F);
            translateToHand(side);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            boolean l = side == EnumHandSide.LEFT;
            GlStateManager.translate((l ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            Minecraft.getMinecraft().getItemRenderer().renderItemSide(e, s, t, l);
            GlStateManager.popMatrix();
        }
    }

}
