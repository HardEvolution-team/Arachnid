package com.electrifiedded.arachnid.spawn;

import java.util.Random;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ambient cobwebs around a player, including the ceiling webs of big caves. */
final class Cobwebs {
    private Cobwebs() {}

    static int scatter(World world, EntityPlayer player, int wanted, int inner, int outer) {
        if (!world.getGameRules().getBoolean("mobGriefing")) return 0;
        BlockPos centre = new BlockPos(player);
        int webs = cornerWebs(world, player, centre, wanted, inner, outer);
        if (inBigCave(world, centre)) {
            webs += ceilingWebs(world, player, centre, wanted + 2 + world.rand.nextInt(3), outer + 6);
        }
        return webs;
    }

    private static int spread(Random random, int radius) { return random.nextInt(radius * 2 + 1) - radius; }

    /** webs in nooks: two solid neighbours, or a roof; unseen places are preferred for most of the attempts */
    private static int cornerWebs(World world, EntityPlayer player, BlockPos centre, int wanted, int inner, int outer) {
        Random random = world.rand;
        int placed = 0;
        int attempts = wanted * 40, patient = wanted * 25;
        for (int attempt = 0; placed < wanted && attempt < attempts; attempt++) {
            BlockPos cell = centre.add(spread(random, outer), random.nextInt(9) - 3, spread(random, outer));
            if (cell.distanceSq(centre) < inner * inner || !world.isBlockLoaded(cell) || !world.isAirBlock(cell)) continue;
            if (!isNook(world, cell)) continue;
            if (attempt < patient && SpawnSpots.seen(world, player, cell.down())) continue;
            world.setBlockState(cell, Blocks.WEB.getDefaultState());
            placed++;
        }
        return placed;
    }

    private static boolean isNook(World world, BlockPos cell) {
        int holds = 0;
        for (EnumFacing side : EnumFacing.values()) {
            if (SpawnSpots.sturdy(world, cell.offset(side), side.getOpposite())) holds++;
        }
        return holds >= 2 || SpawnSpots.sturdy(world, cell.up(), EnumFacing.DOWN);
    }

    /** number of air blocks going up from {@code from}, counted to at most {@code limit} */
    private static int headroom(World world, BlockPos from, int limit) {
        int free = 0;
        while (free < limit && world.isAirBlock(from.up(free))) free++;
        return free;
    }

    /** underground with a high roof over most of a 3x3 grid of sample columns */
    private static boolean inBigCave(World world, BlockPos at) {
        if (world.canSeeSky(at)) return false;
        int tall = 0;
        for (int sample = 0; sample < 9; sample++) {
            BlockPos column = at.add((sample % 3 - 1) * 6, 1, (sample / 3 - 1) * 6);
            if (headroom(world, column, 14) >= 6) tall++;
        }
        return tall >= 6;
    }

    private static int ceilingWebs(World world, EntityPlayer player, BlockPos centre, int wanted, int radius) {
        Random random = world.rand;
        int placed = 0;
        for (int attempt = 0; placed < wanted && attempt < wanted * 30; attempt++) {
            BlockPos start = centre.add(spread(random, radius), 2, spread(random, radius));
            if (!world.isBlockLoaded(start)) continue;
            int free = headroom(world, start, 24);
            if (free < 4 || free >= 24 || !SpawnSpots.sturdy(world, start.up(free), EnumFacing.DOWN)) continue;
            BlockPos under = start.up(free - 1);
            if (attempt < wanted * 15 && SpawnSpots.seen(world, player, under.down())) continue;
            world.setBlockState(under, Blocks.WEB.getDefaultState());
            if (random.nextInt(3) == 0 && world.isAirBlock(under.down())) {
                world.setBlockState(under.down(), Blocks.WEB.getDefaultState());
            }
            placed++;
        }
        return placed;
    }
}
