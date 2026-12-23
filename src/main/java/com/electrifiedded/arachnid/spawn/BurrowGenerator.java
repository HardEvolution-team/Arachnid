package com.electrifiedded.arachnid.spawn;

import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.common.Species;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/**
 * BurrowFeature + CaveWebsFeature of the 1.20 original (biome modifiers burrow.json / cave_webs.json):
 * burrow: rarity 1/110, in_square, heightmap MOTION_BLOCKING_NO_LEAVES, overworld minus ocean/river/beach/mushroom;
 * cave webs: count 3, in_square, every overworld biome. Placement math is the original's, 1.12 blocks swapped in
 * (cave_air -> air, rooted dirt -> dirt). Centers are kept inside the 1.12 population window.
 */
public final class BurrowGenerator implements IWorldGenerator {
    public static void register() { GameRegistry.registerWorldGenerator(new BurrowGenerator(), 50); }

    @Override
    public void generate(Random r, int cx, int cz, World w, IChunkGenerator gen, IChunkProvider prov) {
        if (w.isRemote || w.provider.getDimension() != 0) return;
        int bx = cx * 16 + 8, bz = cz * 16 + 8;
        if (ArachnidConfig.CAVE_WEBS)
            for (int i = 0; i < 3; i++) caveWebs(w, r, new BlockPos(bx + 3 + r.nextInt(10), 0, bz + 3 + r.nextInt(10)));
        if (ArachnidConfig.BURROWS && r.nextInt(110) == 0) {
            BlockPos o = new BlockPos(bx + 3 + r.nextInt(10), 0, bz + 3 + r.nextInt(10));
            if (burrowBiome(w.getBiome(o))) burrow(w, r, o);
        }
    }

    static boolean burrowBiome(Biome b) {
        return !BiomeDictionary.hasType(b, BiomeDictionary.Type.OCEAN) && !BiomeDictionary.hasType(b, BiomeDictionary.Type.RIVER)
                && !BiomeDictionary.hasType(b, BiomeDictionary.Type.BEACH) && !BiomeDictionary.hasType(b, BiomeDictionary.Type.MUSHROOM);
    }

    // ---------------------------------------------------------------- burrow

    public static boolean burrow(World w, Random r, BlockPos origin) {
        BlockPos top = surface(w, origin.getX(), origin.getZ());
        if (!ground(w.getBlockState(top.down())) || liquid(w, top)) return false;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4.0;
            BlockPos h = surface(w, top.getX() + (int) Math.round(Math.cos(a) * 4.0), top.getZ() + (int) Math.round(Math.sin(a) * 4.0));
            if (Math.abs(h.getY() - top.getY()) > 2 || liquid(w, h.down())) return false;
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 8; dy++)
            for (int dz = -4; dz <= 4; dz++)
                for (int dx = -4; dx <= 4; dx++)
                    if (w.getBlockState(m.setPos(top.getX() + dx, top.getY() + dy, top.getZ() + dz)).getBlock() instanceof BlockLog) return false;

        int depth = 10 + r.nextInt(5);
        int floor = top.getY() - depth;
        if (floor < 8) return false;
        double ph = r.nextDouble() * 6.28, rad = 2.3;
        for (int y = top.getY(); y >= floor - 1; y--)
            for (int dz = -4; dz <= 4; dz++)
                for (int dx = -4; dx <= 4; dx++)
                    if (liquid(w, m.setPos(top.getX() + dx, y, top.getZ() + dz))) return false;

        double cx = top.getX() + 0.5, cz = top.getZ() + 0.5;
        for (int y = top.getY() + 3; y >= floor + 3; y--) {
            double t = (double) (top.getY() - y) / depth;
            carveDisc(w, m, cx + 0.6 * Math.sin(ph + t * 3.1), y, cz + 0.6 * Math.cos(ph * 0.7 + t * 2.4), rad + 0.3 * Math.sin(ph + y * 0.9));
        }
        double bx = cx + 0.6 * Math.sin(ph + 3.1), bz = cz + 0.6 * Math.cos(ph * 0.7 + 2.4);
        for (int dy = 0; dy <= 3; dy++) carveDisc(w, m, bx, floor + dy, bz, 3.6 * Math.sqrt(1.0 - dy / 4.2 * (dy / 4.2)));
        BlockPos home = new BlockPos(MathHelper.floor(bx), floor, MathHelper.floor(bz));
        IBlockState coarse = Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);

        for (int dz = -4; dz <= 4; dz++)
            for (int dx = -4; dx <= 4; dx++) {
                m.setPos(home.getX() + dx, floor - 1, home.getZ() + dz);
                if (dx * dx + dz * dz <= 13 && !w.getBlockState(m).isOpaqueCube()) w.setBlockState(m, coarse, 2);
            }
        for (int i = 0; i < 14; i++) {
            m.setPos(home.getX() + r.nextInt(9) - 4, floor + r.nextInt(4), home.getZ() + r.nextInt(9) - 4);
            if (w.isAirBlock(m) && touchesWall(w, m)) w.setBlockState(m, Blocks.WEB.getDefaultState(), 2);
        }
        for (int i = 0; i < 4; i++) {
            m.setPos(home.getX() + r.nextInt(5) - 2, floor, home.getZ() + r.nextInt(5) - 2);
            if (w.isAirBlock(m) && (m.getX() != home.getX() || m.getZ() != home.getZ()))
                w.setBlockState(m, r.nextInt(3) == 0 ? Blocks.SKULL.getDefaultState().withProperty(BlockSkull.FACING, EnumFacing.UP)
                        : Blocks.BONE_BLOCK.getDefaultState(), 2);
        }
        for (int y = floor + 4; y < top.getY() - 1; y++) {
            if (r.nextInt(4) != 0) continue;
            double a = r.nextDouble() * 6.28;
            m.setPos(MathHelper.floor(cx + Math.cos(a) * 2.2), y, MathHelper.floor(cz + Math.sin(a) * 2.2));
            if (w.isAirBlock(m) && touchesWall(w, m)) w.setBlockState(m, Blocks.WEB.getDefaultState(), 2);
        }
        for (int dz = -4; dz <= 4; dz++)
            for (int dx = -4; dx <= 4; dx++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < 2.6 || d > 3.9 || r.nextInt(3) == 0) continue;
                BlockPos p = surface(w, top.getX() + dx, top.getZ() + dz).down();
                if (ground(w.getBlockState(p))) w.setBlockState(p, r.nextBoolean() ? coarse : Blocks.DIRT.getDefaultState(), 2);
            }

        double roll = r.nextDouble();
        Species sp = roll < 0.45 ? Species.WOLF : (roll < 0.75 ? Species.BIRDEATER : Species.GIANT);
        AbstractArachnid e = WaveDirector.create(sp, w);
        e.setLocationAndAngles(home.getX() + 0.5, floor, home.getZ() + 0.5, r.nextFloat() * 360.0F, 0.0F);
        e.onInitialSpawn(w.getDifficultyForLocation(home), null);
        e.setBurrowHome(home);
        w.spawnEntity(e);
        return true;
    }

    /** MOTION_BLOCKING_NO_LEAVES heightmap, then down through air/replaceables/snow layers as in the original. */
    static BlockPos surface(World w, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, Math.min(255, w.getHeight(x, z) + 1), z);
        while (m.getY() > 1) {
            BlockPos b = m.down();
            IBlockState s = w.getBlockState(b);
            Material mat = s.getMaterial();
            if (mat != Material.AIR && mat != Material.LEAVES && !s.getBlock().isReplaceable(w, b) && s.getBlock() != Blocks.SNOW_LAYER) break;
            m.setY(m.getY() - 1);
        }
        return m.toImmutable();
    }

    static void carveDisc(World w, BlockPos.MutableBlockPos m, double x, int y, double z, double rr) {
        int r = (int) Math.ceil(rr);
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) {
                int X = MathHelper.floor(x) + dx, Z = MathHelper.floor(z) + dz;
                double ex = X + 0.5 - x, ez = Z + 0.5 - z;
                if (ex * ex + ez * ez > rr * rr) continue;
                m.setPos(X, y, Z);
                IBlockState s = w.getBlockState(m);
                if (s.getBlock() != Blocks.BEDROCK && s.getMaterial() != Material.AIR) w.setBlockState(m, Blocks.AIR.getDefaultState(), 2);
            }
    }

    static boolean touchesWall(World w, BlockPos p) {
        int n = 0;
        for (EnumFacing d : EnumFacing.VALUES) if (w.getBlockState(p.offset(d)).isOpaqueCube()) n++;
        return n >= 2;
    }

    static boolean liquid(World w, BlockPos p) { return w.getBlockState(p).getMaterial().isLiquid(); }

    static boolean ground(IBlockState s) {
        Block b = s.getBlock();
        Material m = s.getMaterial();
        return m == Material.GROUND || m == Material.GRASS || m == Material.SAND || b == Blocks.GRAVEL || b == Blocks.SNOW
                || b == Blocks.STONE || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY;
    }

    // ---------------------------------------------------------------- cave webs

    public static int caveWebs(World w, Random r, BlockPos o) {
        int top = oceanFloor(w, o.getX(), o.getZ()) - 10, airRun = 0, placed = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = 6; y < top && placed == 0; y++) {
            m.setPos(o.getX(), y, o.getZ());
            IBlockState s = w.getBlockState(m);
            if (s.getMaterial() == Material.AIR) { airRun++; continue; }
            if (airRun >= 7 && s.isOpaqueCube() && !s.getMaterial().isLiquid() && wide(w, m.down())) placed = spin(w, r, m.down().toImmutable());
            airRun = 0;
        }
        return placed;
    }

    static int oceanFloor(World w, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, Math.min(255, w.getHeight(x, z) + 1), z);
        while (m.getY() > 0 && !w.getBlockState(m).getMaterial().blocksMovement()) m.setY(m.getY() - 1);
        return m.getY() + 1;
    }

    static boolean wide(World w, BlockPos under) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int air = 0;
        for (int dz = -3; dz <= 3; dz += 3)
            for (int dx = -3; dx <= 3; dx += 3)
                if (w.isAirBlock(m.setPos(under.getX() + dx, under.getY() - 1, under.getZ() + dz))) air++;
        return air >= 7;
    }

    static int spin(World w, Random r, BlockPos c) {
        int n = 3 + r.nextInt(6), done = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n * 4 && done < n; i++) {
            m.setPos(c.getX() + r.nextInt(7) - 3, c.getY() + 3, c.getZ() + r.nextInt(7) - 3);
            for (int k = 0; k < 6 && !w.isAirBlock(m); k++) m.setY(m.getY() - 1);
            if (!w.isAirBlock(m) || !w.getBlockState(m.up()).isOpaqueCube()) continue;
            int drop = r.nextInt(5) == 0 ? 1 + r.nextInt(2) : 0;
            for (int k = 0; k <= drop; k++) {
                BlockPos p = m.down(k);
                if (!w.isAirBlock(p)) break;
                w.setBlockState(p, Blocks.WEB.getDefaultState(), 2);
                done++;
            }
        }
        return done;
    }
}
