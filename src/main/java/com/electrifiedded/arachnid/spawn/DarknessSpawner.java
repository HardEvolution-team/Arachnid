package com.electrifiedded.arachnid.spawn;

import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.spider.SpiderBreeds;
import com.electrifiedded.arachnid.common.Species;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;

/** Rare pitch-dark spawns in the Overworld (1.20 dark_spiders biome modifier + spawn placement rules). */
public final class DarknessSpawner {
    public static final int NIGHTMARE_BOOST = 10;

    /** same weights/group sizes as data/arachnid/forge/biome_modifier/dark_spiders.json */
    public static void register() {
        List<Biome> over = new ArrayList<>();
        for (Biome b : Biome.REGISTRY) {
            if (b == null) continue;
            if (BiomeDictionary.hasType(b, BiomeDictionary.Type.NETHER) || BiomeDictionary.hasType(b, BiomeDictionary.Type.END)
                    || BiomeDictionary.hasType(b, BiomeDictionary.Type.VOID) || BiomeDictionary.hasType(b, BiomeDictionary.Type.MUSHROOM)) continue;
            over.add(b);
        }
        Biome[] arr = over.toArray(new Biome[0]);
        EntityRegistry.addSpawn(SpiderBreeds.Giant.class, 2, 1, 1, EnumCreatureType.MONSTER, arr);
        EntityRegistry.addSpawn(SpiderBreeds.Cellar.class, 2, 1, 1, EnumCreatureType.MONSTER, arr);
        EntityRegistry.addSpawn(SpiderBreeds.Birdeater.class, 1, 1, 1, EnumCreatureType.MONSTER, arr);
        EntityRegistry.addSpawn(SpiderBreeds.Widow.class, 2, 5, 6, EnumCreatureType.MONSTER, arr);
        EntityRegistry.addSpawn(SpiderBreeds.Jumper.class, 3, 1, 1, EnumCreatureType.MONSTER, arr);
        EntityRegistry.addSpawn(SpiderBreeds.Wolf.class, 2, 1, 1, EnumCreatureType.MONSTER, arr);
    }

    /** SpiderEntity.getCanSpawnHere (only the natural spawner and mob spawners call it) */
    public static boolean canSpawn(AbstractArachnid e) {
        World w = e.world;
        if (w.getDifficulty() == EnumDifficulty.PEACEFUL || !ArachnidConfig.NATURAL_SPAWNS || w.provider.getDimension() != 0) return false;
        BlockPos pos = new BlockPos(e.posX, e.getEntityBoundingBox().minY, e.posZ);
        return pitchDark(w, pos) && room(w, pos, e.species());
    }

    public static boolean pitchDark(World w, BlockPos pos) {
        if (w.getLightFor(EnumSkyBlock.BLOCK, pos) > 0) return false;
        int sky;
        if (w.isThundering()) {
            int old = w.getSkylightSubtracted();
            w.setSkylightSubtracted(10);
            sky = w.getLightFromNeighbors(pos);
            w.setSkylightSubtracted(old);
        } else {
            sky = w.getLightFromNeighbors(pos);
        }
        return sky == 0;
    }

    static boolean room(World w, BlockPos pos, Species sp) {
        int h = 1, r = 0;
        if (sp == Species.GIANT || sp == Species.CELLAR || sp == Species.WOLF) { h = 3; r = 1; }
        else if (sp == Species.BIRDEATER) { h = 4; r = 1; }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = 0; y < h; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) {
                    m.setPos(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
                    IBlockState s = w.getBlockState(m);
                    if (s.getCollisionBoundingBox(w, m) != null || s.getMaterial().isLiquid()) return false;
                }
        for (int z = -r; z <= r; z++)
            for (int x = -r; x <= r; x++) {
                m.setPos(pos.getX() + x, pos.getY() - 1, pos.getZ() + z);
                if (w.getBlockState(m).getCollisionBoundingBox(w, m) == null) return false;
            }
        return true;
    }

    @SubscribeEvent
    public void boostNightmareSpawns(WorldEvent.PotentialSpawns e) {
        if (e.getType() != EnumCreatureType.MONSTER || !ArachnidConfig.nightmare() || !ArachnidConfig.NATURAL_SPAWNS) return;
        List<Biome.SpawnListEntry> extra = new ArrayList<>();
        for (Biome.SpawnListEntry d : e.getList()) {
            if (AbstractArachnid.class.isAssignableFrom(d.entityClass))
                extra.add(new Biome.SpawnListEntry(d.entityClass, d.itemWeight * (NIGHTMARE_BOOST - 1), d.minGroupCount, d.maxGroupCount));
        }
        e.getList().addAll(extra);
    }
}
