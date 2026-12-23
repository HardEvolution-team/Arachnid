package com.electrifiedded.arachnid.world;

import com.electrifiedded.archaiclib.modern.world.VoxelQuery;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;

/** ARACHNID's world view: lib voxel queries + spider/snake specific block classes. */
public final class WorldQuery extends VoxelQuery {
    public WorldQuery(World world) { super(world); }

    public World level() { return world; }

    /** 1.20 #wooden_doors */
    public static boolean isWoodenDoor(IBlockState s) {
        return s.getBlock() instanceof BlockDoor && s.getMaterial() == Material.WOOD;
    }

    /** glass, glass panes and any door - what the titanoboa smashes through */
    public static boolean snakeBreakableState(IBlockState s) {
        return s.getBlock() instanceof BlockGlass || s.getBlock() instanceof BlockStainedGlass
                || (s.getBlock() instanceof BlockPane && s.getMaterial() == Material.GLASS) || s.getBlock() instanceof BlockDoor;
    }

    public boolean snakeBreakable(int x, int y, int z) {
        return y >= 0 && snakeBreakableState(state(x, y, z));
    }

    public boolean woodenDoor(int x, int y, int z) {
        return y >= 0 && isWoodenDoor(state(x, y, z));
    }

    public boolean closedWoodenDoor(int x, int y, int z) {
        if (y < 0) return false;
        IBlockState s = state(x, y, z);
        if (!isWoodenDoor(s)) return false;
        IBlockState act = s.getActualState(world, mp.setPos(x, y, z));
        return !act.getValue(BlockDoor.OPEN);
    }
}
