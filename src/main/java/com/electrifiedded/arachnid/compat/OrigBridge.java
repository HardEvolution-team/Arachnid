package com.electrifiedded.arachnid.compat;

import com.electrifiedded.arachnid.core.OriginalFiles;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.12.2 stand-ins for the few Minecraft 1.20.1 calls made by the original ARACHNID classes that run from the
 * player's original jar (see archaic_code/arachnid.json and ArchaiLib OriginalCode). Each method replaces one call.
 */
public final class OrigBridge {
    private OrigBridge() {}

    public static final Object LEAVES = "leaves", SAND = "sand", DOORS = "doors", GLASS = "glass", GLASS_PANES = "glass_panes";
    public static final Object AXIS_Y = "y";

    /** Level.getMinBuildHeight */
    public static int minY(World w) { return 0; }

    /** BlockState.is(TagKey) for the tags the original uses */
    public static boolean is(IBlockState s, Object tag) {
        Block b = s.getBlock();
        Material m = s.getMaterial();
        if (tag == LEAVES) return m == Material.LEAVES;
        if (tag == SAND) return m == Material.SAND;
        if (tag == DOORS) return b instanceof BlockDoor;
        if (tag == GLASS) return b instanceof BlockGlass || b instanceof BlockStainedGlass || (m == Material.GLASS && !(b instanceof BlockPane));
        if (tag == GLASS_PANES) return b instanceof BlockPane && m == Material.GLASS;
        return false;
    }

    public static boolean isAir(IBlockState s) { return s.getMaterial() == Material.AIR; }

    public static Block block(IBlockState s) { return s.getBlock(); }

    /** Collision boxes of one block, relative to the block (VoxelShape stand-in). */
    public static final class Shape {
        final List<AxisAlignedBB> boxes;
        Shape(List<AxisAlignedBB> boxes) { this.boxes = boxes; }
    }

    public static Shape collisionShape(IBlockState s, World w, BlockPos p) {
        List<AxisAlignedBB> out = new ArrayList<>();
        s.addCollisionBoxToList(w, p, new AxisAlignedBB(p), out, null, false);
        List<AxisAlignedBB> rel = new ArrayList<>(out.size());
        for (AxisAlignedBB bb : out) rel.add(bb.offset(-p.getX(), -p.getY(), -p.getZ()));
        return new Shape(rel);
    }

    public static boolean shapeEmpty(Shape s) { return s.boxes.isEmpty(); }

    /** VoxelShape.max(axis); only Y is used */
    public static double shapeMax(Shape s, Object axis) {
        double m = Double.NEGATIVE_INFINITY;
        for (AxisAlignedBB bb : s.boxes) m = Math.max(m, bb.maxY);
        return m;
    }

    /** 1.20 BlockPos.asLong (only used as a hash key) */
    public static long asLong(int x, int y, int z) {
        return ((long) x & 67108863L) << 38 | ((long) y & 4095L) | ((long) z & 67108863L) << 12;
    }

    public static Logger logger() { return LogManager.getLogger("arachnid"); }

    public static PacketBuffer writeVarInt(PacketBuffer b, int v) { return b.writeVarInt(v); }

    public static int readVarInt(PacketBuffer b) { return b.readVarInt(); }

    /** Class.getResourceAsStream: the original's data files are read from the original jar */
    public static InputStream resource(Class<?> c, String path) {
        InputStream in = OriginalFiles.open(path);
        return in != null ? in : c.getResourceAsStream(path);
    }
}
