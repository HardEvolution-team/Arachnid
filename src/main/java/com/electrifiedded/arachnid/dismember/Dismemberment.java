package com.electrifiedded.arachnid.dismember;

import com.electrifiedded.arachnid.limbs.ClientLimbs;
import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.net.ArachnidNetwork;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;

/** Lost-limb bit mask in persistent player data, synced to trackers. */
public final class Dismemberment {
    public static final int LEFT_ARM = 1, RIGHT_ARM = 2, LEFT_LEG = 4, RIGHT_LEG = 8, ALL = 15;
    public static final int[] ORDER = {1, 8, 2, 4};
    static final String KEY = "arachnid_lost_limbs";

    public static int lost(EntityPlayer p) {
        return p.world.isRemote ? ClientLimbs.get(p.getUniqueID()) : p.getEntityData().getInteger(KEY);
    }

    public static boolean missing(EntityPlayer p, int limb) { return (lost(p) & limb) != 0; }

    public static int armBit(EnumHandSide arm) { return arm == EnumHandSide.LEFT ? LEFT_ARM : RIGHT_ARM; }

    public static EnumHandSide armOf(EntityPlayer p, EnumHand hand) {
        // EnumHandSide.opposite() is client only
        EnumHandSide main = p.getPrimaryHand();
        if (hand == EnumHand.MAIN_HAND) return main;
        return main == EnumHandSide.LEFT ? EnumHandSide.RIGHT : EnumHandSide.LEFT;
    }

    public static boolean handMissing(EntityPlayer p, EnumHand hand) { return missing(p, armBit(armOf(p, hand))); }

    public static int legsLeft(EntityPlayer p) {
        int m = lost(p);
        return ((m & LEFT_LEG) == 0 ? 1 : 0) + ((m & RIGHT_LEG) == 0 ? 1 : 0);
    }

    public static void set(EntityPlayerMP p, int mask) {
        p.getEntityData().setInteger(KEY, mask & ALL);
        sync(p);
    }

    public static void sync(EntityPlayerMP p) {
        ArachnidNetwork.LimbPacket m = new ArachnidNetwork.LimbPacket(p.getUniqueID(), lost(p));
        ArachnidNetwork.CH.sendToAllTracking(m, p);
        if (p.connection != null) ArachnidNetwork.CH.sendTo(m, p);
    }

    public static void sendTo(EntityPlayerMP about, EntityPlayerMP viewer) {
        ArachnidNetwork.CH.sendTo(new ArachnidNetwork.LimbPacket(about.getUniqueID(), lost(about)), viewer);
    }

    static String key(int limb) { return SeveredLimbItem.key(limb); }

    public static boolean dismember(EntityPlayerMP p, Vector3d awayFromSpider) {
        if (!ArachnidConfig.LIMB_LOSS || p.isCreative() || p.isSpectator()) return false;
        int m = lost(p);
        int next = 0;
        for (int b : ORDER) if ((m & b) == 0) { next = b; break; }
        if (next == 0) return false;
        set(p, m | next);
        ArachnidMod.LOG.info("[ARACHNID] {} lost a limb (mask {} -> {})", p.getName(), m, m | next);
        WorldServer level = p.getServerWorld();
        SeveredLimbEntity limb = new SeveredLimbEntity(level);
        limb.tearFrom(p, next, awayFromSpider);
        level.spawnEntity(limb);
        BloodEffects.spatter(level, limb.posX, limb.posY, limb.posZ, new Vec3d(awayFromSpider.x, 0.3, awayFromSpider.z), 70, 0.45);
        float pitch = 0.9F + level.rand.nextFloat() * 0.2F;
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.GORE_CRACK(), SoundCategory.PLAYERS, 1.5F, pitch);
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.GORE_SPLAT(), SoundCategory.PLAYERS, 1.3F, 0.8F);
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.HONEY_BREAK, SoundCategory.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.BERRY_HURT, SoundCategory.PLAYERS, 1.2F, 0.5F);
        ITextComponent msg = new TextComponentTranslation("arachnid.limb." + key(next));
        if (next == LEFT_LEG || next == RIGHT_LEG)
            msg.appendText(" ").appendSibling(new TextComponentTranslation(legsLeft(p) == 1 ? "arachnid.limb.hop" : "arachnid.limb.crawl"));
        msg.getStyle().setColor(TextFormatting.DARK_RED);
        p.sendStatusMessage(msg, true);
        dropUnusableHands(p);
        return true;
    }

    public static int reattachTarget(EntityPlayer p, ItemStack limbItem) {
        int l = SeveredLimbItem.limb(limbItem);
        int other;
        switch (l) {
            case 1: other = 2; break;
            case 2: other = 1; break;
            case 4: other = 8; break;
            default: other = 4;
        }
        return missing(p, l) ? l : (missing(p, other) ? other : 0);
    }

    public static void reattach(EntityPlayerMP p, int limb) {
        set(p, lost(p) & ~limb);
        ArachnidMod.LOG.info("[ARACHNID] {} reattached a limb (mask now {})", p.getName(), lost(p));
        WorldServer level = p.getServerWorld();
        boolean arm = limb == 1 || limb == 2;
        BloodEffects.spatter(level, p.posX, p.posY + (arm ? 1.3 : 0.6), p.posZ, new Vec3d(0.0, 0.2, 0.0), 14, 0.25);
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.GORE_SPLAT(), SoundCategory.PLAYERS, 1.0F, 1.2F);
        level.playSound(null, p.posX, p.posY, p.posZ, ModSounds.GORE_CRACK(), SoundCategory.PLAYERS, 0.6F, 1.3F);
        level.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, SoundCategory.PLAYERS, 1.0F, 0.8F);
        ITextComponent msg = new TextComponentTranslation("arachnid.limb.reattach." + key(limb));
        msg.getStyle().setColor(TextFormatting.GREEN);
        p.sendStatusMessage(msg, true);
    }

    public static void dropUnusableHands(EntityPlayerMP p) {
        if (handMissing(p, EnumHand.OFF_HAND) && !p.getHeldItemOffhand().isEmpty()) {
            ItemStack st = p.getHeldItemOffhand().copy();
            p.setHeldItem(EnumHand.OFF_HAND, ItemStack.EMPTY);
            p.dropItem(st, true, false);
        }
    }

    private Dismemberment() {}
}
