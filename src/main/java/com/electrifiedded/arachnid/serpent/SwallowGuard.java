package com.electrifiedded.arachnid.serpent;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;

/** A swallowed player can not get out, be hurt by anything else, hit or use anything. */
public final class SwallowGuard {
    public static TitanoboaEntity holder(Entity e) {
        if (e instanceof EntityPlayer && e.getRidingEntity() instanceof TitanoboaEntity) {
            TitanoboaEntity s = (TitanoboaEntity) e.getRidingEntity();
            return s.swallow.holds((EntityPlayer) e) ? s : null;
        }
        return null;
    }

    @SubscribeEvent
    public void noEscape(EntityMountEvent e) {
        if (e.isDismounting() && e.getEntityBeingMounted() instanceof TitanoboaEntity && e.getEntityMounting() instanceof EntityPlayer) {
            TitanoboaEntity s = (TitanoboaEntity) e.getEntityBeingMounted();
            EntityPlayer p = (EntityPlayer) e.getEntityMounting();
            if (s.swallow.holds(p) && !s.swallow.lettingGo() && p.isEntityAlive() && !s.isDefeated()) e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void noHarm(LivingAttackEvent e) {
        if (holder(e.getEntity()) != null && !SwallowProcess.isSwallowed(e.getSource())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void noHitting(AttackEntityEvent e) {
        if (holder(e.getEntityPlayer()) != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public void noUsing(PlayerInteractEvent e) {
        if (e.isCancelable() && holder(e.getEntityPlayer()) != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public void loggedOut(PlayerLoggedOutEvent e) {
        TitanoboaEntity s = holder(e.player);
        if (s != null) s.swallow.complete(e.player);
    }
}
