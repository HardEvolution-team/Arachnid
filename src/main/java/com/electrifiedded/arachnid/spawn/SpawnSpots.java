package com.electrifiedded.arachnid.spawn;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.block.material.Material;

/** Finds places for wave spiders: out of sight, with room for the body, on the surface or in the caves. */
final class SpawnSpots {
    private static final int CAVE_PICKS = 24, RING_PICKS = 64, CAVE_BUDGET = 150000;

    private SpawnSpots() {}

    /** @param height blocks of free room the body needs; @return null if no spot exists */
    static BlockPos pickSpawnSpot(World world, EntityPlayer player, int height, double nearest, double farthest) {
        BlockPos origin = new BlockPos(player);
        boolean outdoors = world.canSeeSky(origin.up());
        if (!outdoors) {
            List<BlockPos> floors = reachableFloors(world, origin, height, nearest, farthest);
            if (floors.isEmpty()) floors = reachableFloors(world, origin, height, 6.0, farthest);
            if (!floors.isEmpty()) return hiddenCaveSpot(world, player, floors);
        }
        return ringSpot(world, player, origin, outdoors, height, nearest, farthest);
    }

    private static BlockPos hiddenCaveSpot(World world, EntityPlayer player, List<BlockPos> floors) {
        BlockPos visible = null;
        for (int attempt = 0; attempt < CAVE_PICKS; attempt++) {
            BlockPos candidate = floors.get(world.rand.nextInt(floors.size()));
            if (!seen(world, player, candidate)) return candidate;
            if (visible == null) visible = candidate;
        }
        return visible;
    }

    /** random columns in a ring around the player; a visible spot is kept only as a last resort */
    private static BlockPos ringSpot(World world, EntityPlayer player, BlockPos origin, boolean outdoors, int height,
                                     double nearest, double farthest) {
        Random random = world.rand;
        BlockPos visible = null;
        for (int attempt = 0; attempt < RING_PICKS; attempt++) {
            double angle = 2.0 * Math.PI * random.nextDouble();
            double range = nearest + (farthest - nearest) * random.nextDouble();
            BlockPos column = new BlockPos(player.posX + range * Math.cos(angle), origin.getY(), player.posZ + range * Math.sin(angle));
            if (!world.isBlockLoaded(column)) continue;
            BlockPos candidate = null;
            if (outdoors) {
                BlockPos surface = world.getTopSolidOrLiquidBlock(column);
                if (Math.abs(surface.getY() - player.posY) < 24.0 && fitsSpider(world, surface, height)) candidate = surface;
            }
            if (candidate == null) candidate = closestLevel(world, column, height, 10);
            if (candidate == null) continue;
            if (!seen(world, player, candidate)) return candidate;
            if (visible == null) visible = candidate;
        }
        return visible;
    }

    /** the standing place in this column whose height differs least from the column's own */
    private static BlockPos closestLevel(World world, BlockPos column, int height, int reach) {
        for (int step = 0; step <= 2 * reach; step++) {
            int offset = (step & 1) == 0 ? step / 2 : -(step / 2 + 1);
            BlockPos candidate = column.up(offset);
            if (fitsSpider(world, candidate, height)) return candidate;
        }
        return null;
    }

    /** floods the open space around the start and returns the standing places within the wanted distance */
    private static List<BlockPos> reachableFloors(World world, BlockPos start, int height, double nearest, double farthest) {
        List<BlockPos> floors = new ArrayList<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        frontier.add(start);
        visited.add(start.toLong());
        double edge = (farthest + 4.0) * (farthest + 4.0);
        while (!frontier.isEmpty() && visited.size() < CAVE_BUDGET) {
            BlockPos here = frontier.poll();
            double distance = here.distanceSq(start);
            if (distance >= nearest * nearest && distance <= farthest * farthest && fitsSpider(world, here, height)) floors.add(here);
            for (EnumFacing side : EnumFacing.values()) {
                BlockPos next = here.offset(side);
                if (next.distanceSq(start) > edge || Math.abs(next.getY() - start.getY()) > 16) continue;
                if (visited.add(next.toLong()) && world.isBlockLoaded(next) && open(world, next)
                        && world.getBlockState(next).getMaterial() != Material.LAVA) {
                    frontier.add(next);
                }
            }
        }
        return floors;
    }

    private static boolean open(World world, BlockPos pos) {
        return world.getBlockState(pos).getCollisionBoundingBox(world, pos) == null;
    }

    /** a standing place close to {@code centre}, for spiders that arrive together */
    static BlockPos near(World world, BlockPos centre, int radius, int height) {
        Random random = world.rand;
        for (int attempt = 0; attempt < 16; attempt++) {
            BlockPos top = centre.add(random.nextInt(radius * 2 + 1) - radius, 2, random.nextInt(radius * 2 + 1) - radius);
            for (int down = 0; down < 5; down++) {
                if (fitsSpider(world, top.down(down), height)) return top.down(down);
            }
        }
        return null;
    }

    static boolean sturdy(World world, BlockPos pos, EnumFacing face) {
        return world.getBlockState(pos).isSideSolid(world, pos, face);
    }

    private static boolean fitsSpider(World world, BlockPos feet, int height) {
        if (feet.getY() < 1 || feet.getY() + height > 255) return false;
        BlockPos floor = feet.down();
        if (world.getBlockState(floor).getMaterial().isLiquid() || !sturdy(world, floor, EnumFacing.UP)) return false;
        for (int k = 0; k < height; k++) {
            BlockPos cell = feet.up(k);
            if (world.getBlockState(cell).getMaterial().isLiquid() || !open(world, cell)) return false;
        }
        return true;
    }

    static boolean seen(World world, EntityPlayer player, BlockPos spot) {
        Vec3d body = new Vec3d(spot).add(0.5, 1.5, 0.5);
        return world.rayTraceBlocks(player.getPositionEyes(1.0F), body, false, true, false) == null;
    }
}
