package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.brain.SpiderBrain;
import com.electrifiedded.arachnid.core.ModSounds;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;

/** A jumping spider that gets hit puffs up into a big hostile one. */
final class JumperInflation {
    private static final double HEALTH = 90.0, ARMOR = 4.0, RANGE = 48.0;
    private static final int DURATION = 30;
    private static final float FULL_HEIGHT = 3.0F;
    private static final int HOSTILE_FLAG = ArachnidDataSync.HOSTILE;

    private final AbstractArachnid spider;
    private boolean hostile;
    private int ticks = -1;

    JumperInflation(AbstractArachnid spider) { this.spider = spider; }

    /** server flag */
    boolean provoked() { return hostile; }

    boolean growing() { return ticks >= 0; }

    /** valid on both sides */
    boolean hostile() {
        return spider.world.isRemote ? (spider.getDataManager().get(AbstractArachnid.D_FLAGS) & HOSTILE_FLAG) != 0 : hostile;
    }

    boolean small() { return spider.species().jumper && !hostile() && !growing(); }

    boolean start() {
        if (!spider.species().jumper || hostile) return false;
        hostile = true;
        ticks = 0;
        spider.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        spider.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(ARMOR);
        spider.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(RANGE);
        spider.setHealth(spider.getMaxHealth());
        spider.playSound(ModSounds.PUFFER_BLOW_UP, 1.6F, 0.75F);
        spider.playSound(ModSounds.SPIDER_HISS(), 1.0F, 1.9F);
        return true;
    }

    void tick(SpiderBrain brain, SpiderVoice voice) {
        if (!growing()) return;
        ticks++;
        double k = Math.min(1.0, ticks / (double) DURATION);
        double e = k < 0.8 ? 1.08 * smooth(k / 0.8) : 1.08 - 0.08 * smooth((k - 0.8) / 0.2);
        float h = (float) (0.5 + 2.5 * e);
        spider.publishHeight(h);
        brain.resize(h);
        if (spider.world instanceof WorldServer && ticks % 2 == 0)
            ((WorldServer) spider.world).spawnParticle(EnumParticleTypes.CLOUD, spider.posX, spider.posY + h * 0.4, spider.posZ,
                    5, h * 0.45, h * 0.25, h * 0.45, 0.02);
        if (ticks % 10 == 5) voice.hiss(0.8F + ticks * 0.03F);
        if (k >= 1.0) {
            ticks = -1;
            brain.growing = false;
            brain.resize(FULL_HEIGHT);
            spider.publishHeight(FULL_HEIGHT);
            spider.playSound(ModSounds.SPIDER_CALL(), 2.0F, 0.75F);
            spider.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.8F, 0.6F);
        }
    }

    /** after loading a provoked jumper */
    void restore() {
        hostile = true;
        byte flags = spider.getDataManager().get(AbstractArachnid.D_FLAGS);
        spider.getDataManager().set(AbstractArachnid.D_FLAGS, (byte) (flags | HOSTILE_FLAG));
    }

    private static double smooth(double x) { return x * x * (3.0 - 2.0 * x); }
}
