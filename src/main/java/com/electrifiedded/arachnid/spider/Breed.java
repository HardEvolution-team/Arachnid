package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.common.Species;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.dismember.Dismemberment;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import org.joml.Vector3d;

/** Everything the entity shell does differently from one species to another, in one table. */
enum Breed {
    //        hp  dmg armor range kb speed xp width height | leg talk | attack vol/pitch | stride vol/pitch | bite drops vol/pitch splat knock
    CELLAR   ( 50,  5, 2, 48, 1.0, 0.2, 20, 0.2, 0.12,  0.5F, 100,  1.0F, 1.0F,   7.0, 0.7F, 1.2F,  34, 1.2F, 1.0F,  1.0F, 1.0),
    BIRDEATER(150, 12, 6, 64, 1.0, 0.3, 40, 0.3, 0.2,   0.6F, 100,  1.8F, 0.6F,   4.0, 1.5F, 0.7F,  50, 1.2F, 0.75F, 1.0F, 1.0),
    JUMPER   ( 10,  7, 0, 32, 1.0, 0.3, 25, 0.4, 0.3,   0.6F, 100,  1.4F, 0.9F,   5.0, 1.1F, 0.9F,  34, 1.2F, 1.0F,  1.0F, 1.0),
    WOLF     ( 60,  6, 3, 48, 1.0, 0.3, 25, 0.3, 0.2,   0.6F, 100,  1.4F, 0.8F,   5.0, 1.1F, 0.9F,  34, 1.2F, 1.0F,  1.0F, 1.0),
    WIDOW    ( 12,  1, 0, 40, 0.3, 0.4,  5, 0.4, 0.25,  0.6F, 140,  0.5F, 1.55F,  4.0, 1.1F, 0.9F,  16, 0.6F, 1.6F,  0.5F, 0.3),
    GIANT    (120,  6, 4, 48, 1.0, 0.3, 30, 0.3, 0.2,   0.6F, 100,  1.4F, 0.8F,   5.0, 1.1F, 0.9F,  34, 1.2F, 1.0F,  1.0F, 1.0);

    final double health, damage, armor, followRange, knockbackResistance, speed;
    final int experience;
    /** hitbox size per unit of spider scale */
    final double width, height;
    /** share of a hit on a leg that reaches the spider */
    final float legDamage;
    final int talkInterval;
    final float attackVolume, attackPitch;
    final double stride;
    final float stepVolume, stepPitch;
    final int biteBlood;
    final float biteVolume, bitePitch, splatVolume;
    final double knockback;

    Breed(double health, double damage, double armor, double followRange, double knockbackResistance, double speed, int experience,
          double width, double height, float legDamage, int talkInterval, float attackVolume, float attackPitch, double stride,
          float stepVolume, float stepPitch, int biteBlood, float biteVolume, float bitePitch, float splatVolume, double knockback) {
        this.health = health;
        this.damage = damage;
        this.armor = armor;
        this.followRange = followRange;
        this.knockbackResistance = knockbackResistance;
        this.speed = speed;
        this.experience = experience;
        this.width = width;
        this.height = height;
        this.legDamage = legDamage;
        this.talkInterval = talkInterval;
        this.attackVolume = attackVolume;
        this.attackPitch = attackPitch;
        this.stride = stride;
        this.stepVolume = stepVolume;
        this.stepPitch = stepPitch;
        this.biteBlood = biteBlood;
        this.biteVolume = biteVolume;
        this.bitePitch = bitePitch;
        this.splatVolume = splatVolume;
        this.knockback = knockback;
    }

    static Breed of(Species sp) {
        if (sp.cellar) return CELLAR;
        if (sp.birdeater) return BIRDEATER;
        if (sp.jumper) return JUMPER;
        if (sp.wolf) return WOLF;
        if (sp.widow) return WIDOW;
        return GIANT;
    }

    /** what a bite of this breed does on top of the damage */
    void afterBite(AbstractArachnid spider, EntityPlayer p, Vector3d dir) {
        switch (this) {
            case WIDOW:
                p.addPotionEffect(new PotionEffect(MobEffects.POISON, 100, 0));
                p.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 160, 0));
                break;
            case BIRDEATER:
                spider.world.playSound(null, p.posX, p.posY + 1.0, p.posZ, ModSounds.GORE_CRACK(), SoundCategory.HOSTILE, 1.2F, 0.8F);
                break;
            case GIANT:
                if (p instanceof EntityPlayerMP) Dismemberment.dismember((EntityPlayerMP) p, dir);
                break;
            default:
        }
    }
}
