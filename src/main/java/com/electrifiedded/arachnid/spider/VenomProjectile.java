package com.electrifiedded.arachnid.spider;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** The jumping spider's venom spit: green dust trail, 3 damage + 7 s poison. Invisible body (no renderer). */
public class VenomProjectile extends EntityThrowable {
    public static final int POISON_TICKS = 140;
    public static final float DAMAGE = 3.0F;

    public VenomProjectile(World w) { super(w); setSize(0.3F, 0.3F); }

    public VenomProjectile(World w, EntityLivingBase owner) { super(w, owner); setSize(0.3F, 0.3F); }

    @Override
    protected float getGravityVelocity() { return 0.025F; }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (ticksExisted > 120) { setDead(); return; }
        if (world.isRemote && !isDead) {
            for (int i = 0; i < 4; i++) {
                double t = i / 4.0;
                boolean light = i % 2 == 0;
                world.spawnParticle(EnumParticleTypes.REDSTONE, posX + motionX * t, posY + motionY * t, posZ + motionZ * t,
                        light ? 0.35 : 0.15, light ? 0.85 : 0.55, light ? 0.15 : 0.05);
            }
            if (ticksExisted % 2 == 0) world.spawnParticle(EnumParticleTypes.SLIME, posX, posY, posZ, 0, 0, 0);
        }
        if (isInWater()) setDead();
    }

    @Override
    protected void onImpact(RayTraceResult r) {
        if (r.entityHit instanceof AbstractArachnid || r.entityHit instanceof ArachnidHitbox) return;
        if (world.isRemote) return;
        EntityLivingBase owner = getThrower();
        if (r.entityHit instanceof EntityLivingBase) {
            EntityLivingBase target = (EntityLivingBase) r.entityHit;
            if (target.attackEntityFrom(DamageSource.causeThrownDamage(this, owner), DAMAGE))
                target.addPotionEffect(new PotionEffect(MobEffects.POISON, POISON_TICKS, 0));
        }
        WorldServer sl = (WorldServer) world;
        sl.spawnParticle(EnumParticleTypes.SLIME, posX, posY, posZ, 18, 0.25, 0.25, 0.25, 0.06);
        for (int i = 0; i < 14; i++)
            sl.spawnParticle(EnumParticleTypes.REDSTONE, posX + (rand.nextDouble() - 0.5) * 0.7, posY + (rand.nextDouble() - 0.5) * 0.7,
                    posZ + (rand.nextDouble() - 0.5) * 0.7, 0, 0.35, 0.85, 0.15, 1.0);
        sl.spawnParticle(EnumParticleTypes.CLOUD, posX, posY, posZ, 3, 0.15, 0.15, 0.15, 0.02);
        playSound(SoundEvents.ENTITY_SMALL_SLIME_SQUISH, 1.0F, 1.3F);
        setDead();
    }
}
