package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.brain.SpiderBrain;
import com.electrifiedded.arachnid.core.ModSounds;
import javax.annotation.Nullable;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;

/** All the noise one spider makes: idle calls, pitch and volume by size, and cues from what the brain does. */
final class SpiderVoice {
    private final AbstractArachnid spider;
    private SpiderBrain.Behavior lastBehavior;
    private int lastMode;
    private int lastCrawl;
    private double walked;

    SpiderVoice(AbstractArachnid spider) { this.spider = spider; }

    @Nullable
    SoundEvent ambient() {
        if (spider.isSmallJumper()) return roll(3) == 0 ? ModSounds.SPIDER_CHITTER() : null;
        if (spider.camo() > 0.3) return null;
        if (spider.getRNG().nextBoolean()) return SoundEvents.ENTITY_SPIDER_AMBIENT;
        if (spider.species().widow) return ModSounds.SPIDER_CHITTER();
        return roll(3) == 0 ? ModSounds.SPIDER_HISS() : ModSounds.SPIDER_CALL();
    }

    int talkInterval() { return spider.isSmallJumper() ? 160 : spider.breed().talkInterval; }

    private double jumperPitch() {
        return spider.species().jumper ? Math.max(0.9, Math.min(2.0, Math.sqrt(3.0 / spider.bodyHeight()))) : 1.0;
    }

    float pitch() {
        if (spider.species().jumper) return (float) (jumperPitch() * (0.95 + rand() * 0.1));
        double deep = 0.95 * Math.sqrt(0.9 / spider.bodyHeight()) * 1.6 * (spider.species().cellar ? 1.5 : 1.0);
        return (float) Math.max(0.45, Math.min(1.4, deep));
    }

    float volume() {
        float h = spider.bodyHeight();
        if (spider.species().jumper) return 0.35F + h * 0.3F;
        return (1.0F + h * 0.3F) * (spider.species().cellar ? 0.6F : 1.0F);
    }

    /** hiss used for growing and spitting, higher while the jumper is small */
    void hiss(float volume) { play(ModSounds.SPIDER_HISS(), volume, (float) jumperPitch()); }

    /** call once per server tick after the brain */
    void onBrainTick(SpiderBrain brain) {
        behaviorCue(brain.behavior);
        movement(brain);
    }

    private void behaviorCue(SpiderBrain.Behavior now) {
        if (now == lastBehavior) return;
        if (now == SpiderBrain.Behavior.THREAT) {
            play(SoundEvents.ENTITY_SPIDER_AMBIENT, volume() * 1.4F, pitch() * 0.8F);
            play(ModSounds.SPIDER_CALL(), volume() * 1.3F, 0.7F);
        }
        if (now == SpiderBrain.Behavior.WHIRL) {
            play(SoundEvents.ENTITY_SPIDER_AMBIENT, volume(), pitch() * 1.3F);
            play(ModSounds.SPIDER_CHITTER(), volume(), 1.2F);
        }
        if (now == SpiderBrain.Behavior.SWARM && lastBehavior == SpiderBrain.Behavior.IDLE && roll(3) == 0)
            play(ModSounds.SPIDER_CHITTER(), 0.6F, 1.6F + rand() * 0.3F);
        if (now == SpiderBrain.Behavior.WRAP) play(ModSounds.WOOL_PLACE, 1.4F, 0.7F);
        lastBehavior = now;
    }

    private void movement(SpiderBrain brain) {
        Breed breed = spider.breed();
        boolean jumper = spider.species().jumper;
        float jp = (float) jumperPitch();
        if (brain.mode == 3 && lastMode != 3)
            play(ModSounds.SPIDER_ATTACK(), breed.attackVolume, (jumper ? breed.attackPitch * jp : breed.attackPitch) + rand() * 0.1F);
        if (jumper && brain.mode == 1 && lastMode != 1)
            play(SoundEvents.ENTITY_SPIDER_STEP, spider.isSmallJumper() ? 0.25F : 0.9F, Math.min(2.0F, 0.9F * jp));
        if (jumper && brain.behavior == SpiderBrain.Behavior.SIT && brain.threat > 0.4 && roll(60) == 0)
            play(ModSounds.SPIDER_CHITTER(), 0.3F, 2.0F);
        lastMode = brain.mode;
        if (brain.mode != 0 || brain.camo >= 0.3) return;
        boolean small = spider.species().widow || spider.isSmallJumper() || spider.isBabySpider();
        double v = brain.vel.length();
        walked += v * 0.05;
        if (!small && walked > breed.stride) {
            walked = 0.0;
            play(ModSounds.SPIDER_WALK(), breed.stepVolume, breed.stepPitch + rand() * 0.1F);
        }
        if (v > 0.6 && spider.ticksExisted - lastCrawl > 100 && (small || brain.up.y < 0.5)) {
            lastCrawl = spider.ticksExisted;
            play(ModSounds.SPIDER_CRAWL(), small ? 0.3F : 0.9F, small ? 1.5F * (jumper ? jp * 0.8F : 1.0F) : 0.85F);
        }
    }

    private void play(SoundEvent sound, float volume, float pitch) { spider.playSound(sound, volume, pitch); }

    private float rand() { return spider.getRNG().nextFloat(); }

    private int roll(int bound) { return spider.getRNG().nextInt(bound); }
}
