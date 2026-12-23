package com.electrifiedded.arachnid.dismember;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.core.ModSounds;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** A severed limb: a crude club, or put it in the chest/legs slot to reattach a lost limb. */
@SuppressWarnings("deprecation")
public class SeveredLimbItem extends Item {
    public static Item INSTANCE;

    public SeveredLimbItem() {
        setMaxStackSize(1);
        setMaxDamage(64);
        setRegistryName(ArachnidMod.MODID, "severed_limb");
        setTranslationKey(ArachnidMod.MODID + ".severed_limb");
        INSTANCE = this;
    }

    public static ItemStack of(int limb, @Nullable UUID owner, @Nullable String ownerName) {
        ItemStack s = new ItemStack(INSTANCE);
        NBTTagCompound t = new NBTTagCompound();
        t.setByte("Limb", (byte) limb);
        if (owner != null) t.setUniqueId("Owner", owner);
        if (ownerName != null) t.setString("OwnerName", ownerName);
        s.setTagCompound(t);
        return s;
    }

    public static int limb(ItemStack s) {
        return s.hasTagCompound() && s.getTagCompound().hasKey("Limb") ? s.getTagCompound().getByte("Limb") : 2;
    }

    @Nullable
    public static UUID owner(ItemStack s) {
        return s.hasTagCompound() && s.getTagCompound().hasUniqueId("Owner") ? s.getTagCompound().getUniqueId("Owner") : null;
    }

    public static boolean isArm(ItemStack s) { int l = limb(s); return l == 1 || l == 2; }

    public static String key(int limb) {
        switch (limb) {
            case 1: return "left_arm";
            case 2: return "right_arm";
            case 4: return "left_leg";
            default: return "right_leg";
        }
    }

    @Override
    public String getItemStackDisplayName(ItemStack s) {
        return I18n.translateToLocal("item.arachnid.severed_limb." + key(limb(s)));
    }

    @Override
    public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag flag) {
        if (s.hasTagCompound() && s.getTagCompound().hasKey("OwnerName"))
            tip.add(TextFormatting.DARK_RED + I18n.translateToLocalFormatted("item.arachnid.severed_limb.owner", s.getTagCompound().getString("OwnerName")));
        tip.add(TextFormatting.GRAY + I18n.translateToLocal(isArm(s) ? "item.arachnid.severed_limb.reattach_arm" : "item.arachnid.severed_limb.reattach_leg"));
    }

    @Override
    public boolean isValidArmor(ItemStack stack, EntityEquipmentSlot slot, Entity e) {
        return e instanceof EntityPlayer && slot == (isArm(stack) ? EntityEquipmentSlot.CHEST : EntityEquipmentSlot.LEGS)
                && Dismemberment.reattachTarget((EntityPlayer) e, stack) != 0;
    }

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> m = HashMultimap.create();
        if (slot == EntityEquipmentSlot.MAINHAND) {
            boolean arm = isArm(stack);
            m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Limb", arm ? 4.0 : 5.0, 0));
            m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Limb", arm ? -2.4 : -2.9, 0));
        }
        return m;
    }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        boolean arm = isArm(stack);
        if (stack.getItemDamage() + 1 > stack.getMaxDamage())
            attacker.world.playSound(null, attacker.posX, attacker.posY, attacker.posZ, ModSounds.GORE_CRACK(), SoundCategory.PLAYERS, 1.0F, 1.1F);
        stack.damageItem(1, attacker);
        World level = attacker.world;
        if (level instanceof WorldServer) {
            Vec3d d = target.getPositionVector().subtract(attacker.getPositionVector()).normalize();
            BloodEffects.spatter((WorldServer) level, target.posX, target.posY + target.height * 0.6, target.posZ, new Vec3d(d.x, 0.25, d.z), 12, 0.3);
            level.playSound(null, target.posX, target.posY + 1.0, target.posZ, ModSounds.GORE_SPLAT(), SoundCategory.PLAYERS, 0.8F, 1.1F + level.rand.nextFloat() * 0.2F);
            if (!arm) target.knockBack(attacker, 0.5F, -d.x, -d.z);
        }
        return true;
    }

    @Override
    public boolean getIsRepairable(ItemStack a, ItemStack b) { return false; }

    @Override
    public int getItemEnchantability() { return 5; }
}
