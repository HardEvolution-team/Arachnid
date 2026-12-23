package com.electrifiedded.arachnid.spider;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The cobwebs one spider owns: its own web lines (newest 8 kept) and short-lived wraps around prey. */
final class SilkKeeper {
    private static final int MAX_LINES = 8;
    private static final long WRAP_TICKS = 100L;

    private final World world;
    private final ArrayDeque<List<BlockPos>> lines = new ArrayDeque<>();
    private final ArrayDeque<Wrap> wraps = new ArrayDeque<>();

    private static final class Wrap {
        final long placed;
        final BlockPos pos;

        Wrap(long placed, BlockPos pos) { this.placed = placed; this.pos = pos; }
    }

    SilkKeeper(World world) { this.world = world; }

    private boolean griefing() { return world.getGameRules().getBoolean("mobGriefing"); }

    /** places the cells the brain asked for and expires old webs; true if a new line appeared */
    boolean tick(List<List<int[]>> requested) {
        boolean spun = false;
        if (!requested.isEmpty()) {
            boolean allowed = griefing();
            for (List<int[]> cells : requested) {
                if (!allowed) break;
                List<BlockPos> placed = new ArrayList<>();
                for (int[] c : cells) {
                    BlockPos bp = new BlockPos(c[0], c[1], c[2]);
                    if (world.isAirBlock(bp)) {
                        world.setBlockState(bp, Blocks.WEB.getDefaultState());
                        placed.add(bp);
                    }
                }
                if (!placed.isEmpty()) {
                    lines.addLast(placed);
                    spun = true;
                }
            }
            requested.clear();
            while (lines.size() > MAX_LINES) for (BlockPos bp : lines.pollFirst()) remove(bp);
        }
        long now = world.getTotalWorldTime();
        while (!wraps.isEmpty() && now - wraps.peekFirst().placed > WRAP_TICKS) remove(wraps.pollFirst().pos);
        return spun;
    }

    void wrap(BlockPos pos) {
        if (griefing() && world.isAirBlock(pos)) {
            world.setBlockState(pos, Blocks.WEB.getDefaultState());
            wraps.addLast(new Wrap(world.getTotalWorldTime(), pos));
        }
    }

    void clearWraps() {
        while (!wraps.isEmpty()) remove(wraps.pollFirst().pos);
    }

    private void remove(BlockPos pos) {
        if (world.getBlockState(pos).getBlock() == Blocks.WEB) world.setBlockToAir(pos);
    }
}
