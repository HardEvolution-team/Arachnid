package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.dismember.BloodEffects;
import com.electrifiedded.arachnid.brain.SpiderBrain;
import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;

/** Whom a spider hunts, and how the brain sees and hurts that target. */
final class PreyTracker {
    private static final long HISTORY_TICKS = 60L;

    private final AbstractArachnid spider;
    /** where the current target was during the last 3 seconds */
    private final ArrayDeque<Trace> history = new ArrayDeque<>();

    private static final class Trace {
        final long time;
        final Vec3d pos;
        final UUID id;

        Trace(long time, Vec3d pos, UUID id) { this.time = time; this.pos = pos; this.id = id; }
    }

    PreyTracker(AbstractArachnid spider) { this.spider = spider; }

    /** nearest living player within follow range, remembered for {@code moved3s} */
    EntityPlayer nearest() {
        EntityPlayer best = null;
        double range = spider.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).getAttributeValue();
        double bd = range * range;
        for (EntityPlayer p : spider.world.playerEntities) {
            if (p.isSpectator() || !p.isEntityAlive()) continue;
            double d = p.getDistanceSq(spider);
            if (d < bd) { bd = d; best = p; }
        }
        if (best != null) {
            long now = spider.world.getTotalWorldTime();
            UUID id = best.getUniqueID();
            history.addLast(new Trace(now, best.getPositionVector(), id));
            while (!history.isEmpty() && (now - history.peekFirst().time > HISTORY_TICKS || !id.equals(history.peekFirst().id)))
                history.pollFirst();
        }
        return best;
    }

    SpiderBrain.Target player(EntityPlayer p) { return new PlayerTarget(p); }

    static SpiderBrain.Target point(Vector3d p) { return new PointTarget(p); }

    private final class PlayerTarget implements SpiderBrain.Target {
        final EntityPlayer p;

        PlayerTarget(EntityPlayer p) { this.p = p; }

        @Override public Vector3d feet() { return new Vector3d(p.posX, p.posY, p.posZ); }

        @Override public Vector3d eye() { return new Vector3d(p.posX, p.posY + p.getEyeHeight(), p.posZ); }

        @Override
        public Vector3d facing() {
            Vec3d v = p.getLook(1.0F);
            Vector3d f = new Vector3d(v.x, 0.0, v.z);
            return f.lengthSquared() < 1.0E-6 ? new Vector3d(1.0, 0.0, 0.0) : f.normalize();
        }

        @Override
        public double moved3s() {
            return history.isEmpty() ? 0.0 : history.peekFirst().pos.distanceTo(p.getPositionVector());
        }

        @Override public void hurt(float dmg, Vector3d dir) { strike(dmg, dir, false); }

        @Override public void bite(float dmg, Vector3d dir) { strike(dmg, dir, true); }

        boolean strike(float dmg, Vector3d dir, boolean bite) {
            if (p.isCreative() || p.isSpectator()) return false;
            double ref = spider.species().jumper ? 3.0 : spider.species().defaultHeight;
            float amount = (float) spider.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * dmg / 4.0F
                    * Math.max(0.5F, spider.bodyHeight() / (float) ref);
            if (!p.attackEntityFrom(DamageSource.causeMobDamage(spider), amount)) return false;
            Breed breed = spider.breed();
            p.knockBack(spider, (float) (0.3 * dmg * breed.knockback), -dir.x, -dir.z);
            p.velocityChanged = true;
            spider.playSound(SoundEvents.ENTITY_SPIDER_HURT, 1.0F, 0.6F);
            if (bite && spider.world instanceof WorldServer) {
                BloodEffects.bite((WorldServer) spider.world, p.posX, p.posY + p.height * 0.55, p.posZ, new Vec3d(dir.x, 0.2, dir.z), breed.biteBlood);
                spider.playSound(ModSounds.SPIDER_BITE(), breed.biteVolume, breed.bitePitch + spider.getRNG().nextFloat() * 0.1F);
                spider.world.playSound(null, p.posX, p.posY + 1.0, p.posZ, ModSounds.GORE_SPLAT(), SoundCategory.HOSTILE,
                        breed.splatVolume, 0.9F + spider.getRNG().nextFloat() * 0.2F);
                breed.afterBite(spider, p, dir);
            }
            return true;
        }

        @Override
        public void webbed(double seconds) {
            if (p.isCreative()) return;
            int ticks = (int) (seconds * 20.0);
            p.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, ticks, 3));
            p.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, ticks + 40, 0));
            spider.webs().wrap(new BlockPos(p));
        }
    }

    private static final class PointTarget implements SpiderBrain.Target {
        final Vector3d p;

        PointTarget(Vector3d p) { this.p = p; }

        @Override public Vector3d feet() { return new Vector3d(p); }

        @Override public Vector3d eye() { return new Vector3d(p).add(0.0, 1.6, 0.0); }

        @Override public Vector3d facing() { return new Vector3d(0.0, 0.0, 0.0); }

        @Override public double moved3s() { return 99.0; }

        @Override public void hurt(float dmg, Vector3d dir) {}
    }
}
