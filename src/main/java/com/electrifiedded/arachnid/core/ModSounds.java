package com.electrifiedded.arachnid.core;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.archaiclib.legacy.sound.LegacyModSounds;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;

/** Mod sounds (registered from the original sounds.json) + 1.12 stand-ins for 1.20-only vanilla sounds. */
public final class ModSounds {
    private ModSounds() {}

    static SoundEvent s(String n) {
        SoundEvent e = LegacyModSounds.get(ArachnidMod.MODID, n);
        return e != null ? e : SoundEvents.ENTITY_SPIDER_AMBIENT;
    }

    public static SoundEvent SPIDER_ATTACK() { return s("spider.attack"); }
    public static SoundEvent SPIDER_WALK() { return s("spider.walk"); }
    public static SoundEvent SPIDER_APPROACH() { return s("spider.approach"); }
    public static SoundEvent SPIDER_CALL() { return s("spider.call"); }
    public static SoundEvent SPIDER_CHITTER() { return s("spider.chitter"); }
    public static SoundEvent SPIDER_BITE() { return s("spider.bite"); }
    public static SoundEvent SPIDER_HISS() { return s("spider.hiss"); }
    public static SoundEvent SPIDER_CRAWL() { return s("spider.crawl"); }
    public static SoundEvent GORE_SPLAT() { return s("gore.splat"); }
    public static SoundEvent GORE_CRACK() { return s("gore.crack"); }
    public static SoundEvent HEARTBEAT() { return s("heartbeat"); }
    public static SoundEvent HEARTBEAT_FAST() { return s("heartbeat.fast"); }
    public static SoundEvent SNAKE_SLITHER() { return s("titanoboa.slither"); }
    public static SoundEvent SNAKE_HISS() { return s("titanoboa.hiss"); }
    public static SoundEvent SNAKE_SWALLOW() { return s("titanoboa.swallow"); }
    public static SoundEvent SNAKE_STRIKE() { return s("titanoboa.strike"); }
    public static SoundEvent SNAKE_RATTLE() { return s("titanoboa.rattle"); }
    public static SoundEvent SNAKE_OOZE() { return s("titanoboa.ooze"); }
    public static SoundEvent SNAKE_DIGEST() { return s("titanoboa.digest"); }
    public static SoundEvent EVENT_FOGHORN() { return s("event.foghorn"); }

    // 1.20 vanilla sounds missing in 1.12
    public static final SoundEvent RAVAGER_STEP = SoundEvents.ENTITY_IRONGOLEM_STEP;
    public static final SoundEvent PUFFER_BLOW_UP = SoundEvents.ENTITY_SLIME_SQUISH;
    public static final SoundEvent HONEY_BREAK = SoundEvents.BLOCK_SLIME_BREAK;
    public static final SoundEvent BERRY_HURT = SoundEvents.ENTITY_PLAYER_HURT;
    public static final SoundEvent WOOL_PLACE = SoundEvents.BLOCK_CLOTH_PLACE;
}
