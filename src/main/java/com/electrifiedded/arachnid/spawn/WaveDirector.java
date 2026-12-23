package com.electrifiedded.arachnid.spawn;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.spider.ArachnidHitbox;
import com.electrifiedded.arachnid.spider.SpiderBreeds;
import com.electrifiedded.arachnid.common.Species;
import java.util.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Schedules the spider waves and the ambient cobwebs, and spawns each wave. */
public final class WaveDirector {
    static final Map<UUID, Long> NEXT_WEB = new HashMap<>();
    static final int[][] LINES = {{1, 4, 6}, {2, 5}, {3, 5, 2}};

    public static List<WavePlan.Group> plan(int n) { return WavePlan.of(n); }

    /** other mobs never pick a spider (or a piece of one) as target */
    @SubscribeEvent
    public void ignoreArachnids(LivingSetAttackTargetEvent e) {
        Entity t = e.getTarget();
        if ((t instanceof AbstractArachnid || t instanceof ArachnidHitbox) && !(e.getEntityLiving() instanceof EntityPlayer)
                && e.getEntityLiving() instanceof EntityLiving && !(e.getEntityLiving() instanceof AbstractArachnid)) {
            ((EntityLiving) e.getEntityLiving()).setAttackTarget(null);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) return;
        WorldServer over = server.getWorld(0);
        long now = over.getTotalWorldTime();
        if (now % 20L != 0L) return;
        if (ArachnidConfig.EVENTS) {
            WaveSavedData data = WaveSavedData.get(over);
            long maxTicks = 1200L * ArachnidConfig.eventMaxMinutes();
            if (data.next <= 0L || data.next > now + maxTicks) schedule(data, now, over.rand);
            if (now >= data.next) {
                List<EntityPlayerMP> players = eligible(server);
                if (players.isEmpty()) {
                    data.next = now + 1200L;
                    data.markDirty();
                } else {
                    run(server, players);
                }
            }
        }
        if (ArachnidConfig.AMBIENT_WEBS) {
            for (EntityPlayerMP p : eligible(server)) {
                long t = NEXT_WEB.computeIfAbsent(p.getUniqueID(), u -> now + webDelay(over.rand));
                if (now >= t) {
                    NEXT_WEB.put(p.getUniqueID(), now + webDelay(over.rand));
                    Cobwebs.scatter(p.getServerWorld(), p, 1 + over.rand.nextInt(3), 5, 13);
                }
            }
        }
    }

    static long webDelay(Random r) {
        int lo = ArachnidConfig.WEB_MIN_MINUTES;
        int hi = Math.max(lo, ArachnidConfig.WEB_MAX_MINUTES);
        return (long) ((lo + r.nextDouble() * (hi - lo)) * 1200.0);
    }

    static void schedule(WaveSavedData data, long now, Random r) {
        int lo = ArachnidConfig.eventMinMinutes();
        int hi = Math.max(lo, ArachnidConfig.eventMaxMinutes());
        data.next = now + (long) ((lo + r.nextDouble() * (hi - lo)) * 1200.0);
        data.markDirty();
    }

    public static List<EntityPlayerMP> eligible(MinecraftServer server) {
        List<EntityPlayerMP> out = new ArrayList<>();
        for (EntityPlayerMP p : server.getPlayerList().getPlayers()) {
            if (p.isEntityAlive() && !p.isSpectator() && (!p.isCreative() || ArachnidConfig.EVENTS_IN_CREATIVE)
                    && p.world.getDifficulty() != EnumDifficulty.PEACEFUL) out.add(p);
        }
        return out;
    }

    public static long secondsUntilWave(MinecraftServer server) {
        WorldServer over = server.getWorld(0);
        return Math.max(0L, (WaveSavedData.get(over).next - over.getTotalWorldTime()) / 20L);
    }

    public static int run(MinecraftServer server, Collection<EntityPlayerMP> players) {
        WorldServer over = server.getWorld(0);
        WaveSavedData data = WaveSavedData.get(over);
        data.count++;
        List<WavePlan.Group> plan = WavePlan.of(data.count);
        int spawned = 0;
        for (EntityPlayerMP p : players) {
            WorldServer lvl = p.getServerWorld();
            Vec3d firstSpot = null;
            for (WavePlan.Group g : plan) {
                double mult = data.speedMult(g.kind.index());
                List<BlockPos> spots = spawnPack(lvl, p, g, mult, data.count != 2);
                spawned += spots.size();
                ArachnidMod.LOG.info("[ARACHNID] spider event #{} for {}: {}x {} (speed x{}) at {}", data.count, p.getName(), spots.size(), g.kind.id,
                        String.format(Locale.ROOT, "%.2f", mult), spots.isEmpty() ? "nowhere"
                                : spots.get(0) + " (" + Math.round(Math.sqrt(spots.get(0).distanceSq(p.getPosition()))) + " blocks away)");
                if (firstSpot == null && !spots.isEmpty()) firstSpot = new Vec3d(spots.get(0).getX() + 0.5, spots.get(0).getY(), spots.get(0).getZ() + 0.5);
            }
            announce(lvl, p, plan.size(), firstSpot);
            if (plan.stream().anyMatch(gx -> gx.kind == WavePlan.Kind.TITANOBOA)) {
                Vec3d dir = firstSpot != null ? firstSpot.subtract(p.getPositionVector()).normalize() : p.getLookVec().scale(-1.0);
                Vec3d at = p.getPositionVector().add(dir.scale(20.0)).add(0.0, 4.0, 0.0);
                lvl.playSound(null, at.x, at.y, at.z, ModSounds.EVENT_FOGHORN(), SoundCategory.HOSTILE, 5.0F, 0.85F);
            }
            Cobwebs.scatter(lvl, p, 2 + lvl.rand.nextInt(3), 5, 12);
        }
        for (WavePlan.Group gx : plan) data.spawned[gx.kind.index()]++;
        schedule(data, over.getTotalWorldTime(), over.rand);
        return spawned;
    }

    static void announce(World lvl, EntityPlayerMP p, int groups, Vec3d from) {
        TextComponentTranslation msg = new TextComponentTranslation("arachnid.event." + line(groups, lvl.rand));
        msg.getStyle().setColor(groups > 1 ? TextFormatting.DARK_RED : TextFormatting.GRAY).setItalic(true);
        p.sendStatusMessage(msg, true);
        Vec3d dir = from != null ? from.subtract(p.getPositionVector()).normalize() : p.getLookVec().scale(-1.0);
        Vec3d at = p.getPositionVector().add(dir.scale(8.0)).add(0.0, 1.0, 0.0);
        lvl.playSound(null, at.x, at.y, at.z, ModSounds.SPIDER_APPROACH(), SoundCategory.HOSTILE, 2.5F, 0.8F + lvl.rand.nextFloat() * 0.2F);
        lvl.playSound(null, at.x, at.y, at.z, ModSounds.SPIDER_CALL(), SoundCategory.HOSTILE, 1.5F, 0.6F);
    }

    static int line(int groups, Random r) {
        int[] pool = LINES[Math.min(3, Math.max(1, groups)) - 1];
        return pool[r.nextInt(pool.length)];
    }

    public static AbstractArachnid create(Species sp, World w) {
        if (sp == Species.CELLAR) return new SpiderBreeds.Cellar(w);
        if (sp == Species.WIDOW) return new SpiderBreeds.Widow(w);
        if (sp == Species.BIRDEATER) return new SpiderBreeds.Birdeater(w);
        if (sp == Species.JUMPER) return new SpiderBreeds.Jumper(w);
        if (sp == Species.WOLF) return new SpiderBreeds.Wolf(w);
        return new SpiderBreeds.Giant(w);
    }

    static int need(Species sp) { return sp == Species.WIDOW ? 1 : (sp == Species.BIRDEATER ? 4 : 3); }

    public static List<BlockPos> spawnPack(WorldServer lvl, EntityPlayerMP p, WavePlan.Group g, double mult, boolean grownJumpers) {
        List<BlockPos> out = new ArrayList<>();
        if (g.kind == WavePlan.Kind.TITANOBOA) {
            for (int i = 0; i < g.count; i++) {
                BlockPos spot = SpawnSpots.pickSpawnSpot(lvl, p, 3, 30.0, 46.0);
                if (spot == null) continue;
                TitanoboaEntity e = new TitanoboaEntity(lvl);
                e.setLocationAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yawTo(p, spot), 0.0F);
                e.onInitialSpawn(lvl.getDifficultyForLocation(spot), null);
                e.enlistSerpent();
                lvl.spawnEntity(e);
                out.add(spot);
            }
            return out;
        }
        Species sp = g.kind.species;
        double minD = sp == Species.WIDOW ? 16.0 : 22.0;
        double maxD = sp == Species.WIDOW ? 28.0 : 36.0;
        for (int i = 0; i < g.count; i++) {
            BlockPos spot = null;
            if (sp == Species.WIDOW && !out.isEmpty()) spot = SpawnSpots.near(lvl, out.get(0), 3, need(sp));
            if (spot == null) spot = SpawnSpots.pickSpawnSpot(lvl, p, need(sp), minD, maxD);
            if (spot == null) continue;
            AbstractArachnid e = create(sp, lvl);
            e.setLocationAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yawTo(p, spot), 0.0F);
            e.onInitialSpawn(lvl.getDifficultyForLocation(spot), null);
            e.enlistSpider(mult);
            if (sp == Species.JUMPER && grownJumpers) e.inflate();
            lvl.spawnEntity(e);
            out.add(spot);
        }
        return out;
    }

    static float yawTo(EntityPlayer p, BlockPos spot) {
        return (float) Math.toDegrees(Math.atan2(-(p.posX - spot.getX() - 0.5), p.posZ - spot.getZ() - 0.5));
    }

}
