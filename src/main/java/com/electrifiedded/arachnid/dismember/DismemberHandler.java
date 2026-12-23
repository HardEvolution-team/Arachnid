package com.electrifiedded.arachnid.dismember;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event.Result;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Server rules for missing limbs: no hand = no use/mine/attack, fewer legs = no sprint. */
public final class DismemberHandler {
    @SubscribeEvent
    public void login(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent e) {
        if (e.player instanceof EntityPlayerMP) Dismemberment.sync((EntityPlayerMP) e.player);
    }

    @SubscribeEvent
    public void respawn(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent e) {
        if (e.player instanceof EntityPlayerMP) Dismemberment.sync((EntityPlayerMP) e.player);
    }

    @SubscribeEvent
    public void dimension(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.player instanceof EntityPlayerMP) Dismemberment.sync((EntityPlayerMP) e.player);
    }

    @SubscribeEvent
    public void track(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof EntityPlayerMP && e.getEntityPlayer() instanceof EntityPlayerMP)
            Dismemberment.sendTo((EntityPlayerMP) e.getTarget(), (EntityPlayerMP) e.getEntityPlayer());
    }

    @SubscribeEvent
    public void clone(PlayerEvent.Clone e) {
        // limbs grow back on death, carried over through the End portal
        if (!e.isWasDeath())
            e.getEntityPlayer().getEntityData().setInteger(Dismemberment.KEY, e.getOriginal().getEntityData().getInteger(Dismemberment.KEY));
    }

    @SubscribeEvent
    public void useItem(PlayerInteractEvent.RightClickItem e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), e.getHand())) {
            e.setCanceled(true);
            e.setCancellationResult(EnumActionResult.FAIL);
        }
    }

    @SubscribeEvent
    public void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), e.getHand())) {
            e.setUseBlock(Result.DENY);
            e.setUseItem(Result.DENY);
            e.setCanceled(true);
            e.setCancellationResult(EnumActionResult.FAIL);
        }
    }

    @SubscribeEvent
    public void useEntity(PlayerInteractEvent.EntityInteract e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), e.getHand())) {
            e.setCanceled(true);
            e.setCancellationResult(EnumActionResult.FAIL);
        }
    }

    @SubscribeEvent
    public void useEntityAt(PlayerInteractEvent.EntityInteractSpecific e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), e.getHand())) {
            e.setCanceled(true);
            e.setCancellationResult(EnumActionResult.FAIL);
        }
    }

    @SubscribeEvent
    public void mine(PlayerInteractEvent.LeftClickBlock e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), EnumHand.MAIN_HAND)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void breakSpeed(PlayerEvent.BreakSpeed e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), EnumHand.MAIN_HAND)) e.setNewSpeed(0.0F);
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent e) {
        if (Dismemberment.handMissing(e.getEntityPlayer(), EnumHand.MAIN_HAND)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        EntityPlayer p = e.player;
        if (p instanceof EntityPlayerMP && p.isEntityAlive()) reattachFromArmor((EntityPlayerMP) p);
        int lost = Dismemberment.lost(p);
        if (lost == 0) return;
        if (p instanceof EntityPlayerMP && p.ticksExisted % 5 == 0) Dismemberment.dropUnusableHands((EntityPlayerMP) p);
        if (Dismemberment.legsLeft(p) < 2 && p.isSprinting()) p.setSprinting(false);
    }

    static void reattachFromArmor(EntityPlayerMP p) {
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS}) {
            ItemStack st = p.getItemStackFromSlot(slot);
            if (!(st.getItem() instanceof SeveredLimbItem)) continue;
            int target = Dismemberment.reattachTarget(p, st);
            p.setItemStackToSlot(slot, ItemStack.EMPTY);
            if (target != 0) Dismemberment.reattach(p, target);
            else if (!p.inventory.addItemStackToInventory(st)) p.dropItem(st, false);
        }
    }
}
