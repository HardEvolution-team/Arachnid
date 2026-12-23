package com.electrifiedded.arachnid.dismember;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Rigid box of unit mass colliding with block shapes. It is probed at twelve points: the corners and the
 * middles of the four long edges. Contacts are answered one after another with a bounce impulse and a
 * friction impulse limited by it.
 */
final class LimbBody {
    private static final double GRAVITY = 26.0, AIR_DRAG = 0.15, BOUNCE = 0.18, BOUNCE_FROM = 1.5;
    private static final double GRIP = 0.65, SPIN_DAMPING = 0.985;
    /** an upward exit counts as this much shorter than it is, so that resting limbs are pushed up, not sideways */
    private static final double UP_BIAS = 0.05;

    private final double[][] probes;
    private final Vector3d inverseInertia;

    final Vector3d position = new Vector3d();
    final Vector3d velocity = new Vector3d();
    final Vector3d spin = new Vector3d();
    final Quaterniond orientation = new Quaterniond();

    LimbBody(double hx, double hy, double hz) {
        inverseInertia = new Vector3d(3.0 / (hy * hy + hz * hz), 3.0 / (hx * hx + hz * hz), 3.0 / (hx * hx + hy * hy));
        probes = new double[12][];
        for (int i = 0; i < 12; i++) {
            probes[i] = new double[]{(i & 1) == 0 ? -hx : hx, (i / 4 - 1) * hy, (i & 2) == 0 ? -hz : hz};
        }
    }

    private static final class Exit {
        final EnumFacing side;
        final double depth;

        Exit(EnumFacing side, double depth) {
            this.side = side;
            this.depth = depth;
        }
    }

    private Vector3d probe(double[] local) {
        return orientation.transform(new Vector3d(local[0], local[1], local[2])).add(position);
    }

    /** advances by {@code dt} seconds; true if anything was touched */
    boolean advance(World world, double dt) {
        velocity.y -= GRAVITY * dt;
        velocity.mul(1.0 - AIR_DRAG * dt);
        position.fma(dt, velocity);
        double turnRate = spin.length();
        if (turnRate > 1.0E-9) {
            Quaterniond turn = new Quaterniond().fromAxisAngleRad(new Vector3d(spin).div(turnRate), turnRate * dt);
            turn.mul(orientation, orientation).normalize();
        }
        boolean touched = false;
        for (double[] local : probes) {
            Vector3d point = probe(local);
            Exit exit = exitFor(world, point);
            if (exit == null) continue;
            touched = true;
            respond(point, exit);
        }
        return touched;
    }

    /** true if the body would still be supported after sinking by {@code drop} */
    boolean supported(World world, double drop) {
        for (double[] local : probes) {
            Vector3d point = probe(local);
            point.y -= drop;
            if (exitFor(world, point) != null) return true;
        }
        return false;
    }

    private void respond(Vector3d point, Exit exit) {
        Vector3d normal = new Vector3d(exit.side.getXOffset(), exit.side.getYOffset(), exit.side.getZOffset());
        position.fma(0.5 * exit.depth, normal);
        Vector3d arm = point.sub(position, new Vector3d());
        double approach = velocityAt(arm).dot(normal);
        if (approach >= 0.0) return;
        double bounce = approach < -BOUNCE_FROM ? BOUNCE : 0.0;
        double push = -approach * (1.0 + bounce) / resistance(arm, normal);
        apply(arm, new Vector3d(normal).mul(push));

        Vector3d slide = velocityAt(arm);
        slide.fma(-slide.dot(normal), normal);
        double speed = slide.length();
        if (speed > 1.0E-6) {
            Vector3d along = slide.div(speed);
            double drag = Math.min(GRIP * push, speed / resistance(arm, along));
            apply(arm, along.mul(-drag));
        }
        spin.mul(SPIN_DAMPING);
    }

    private Vector3d velocityAt(Vector3d arm) { return spin.cross(arm, new Vector3d()).add(velocity); }

    private Matrix3d inverseInertiaInWorld() {
        Matrix3d rotation = orientation.get(new Matrix3d());
        Matrix3d back = rotation.transpose(new Matrix3d());
        return rotation.scale(inverseInertia).mul(back);
    }

    private double resistance(Vector3d arm, Vector3d direction) {
        Vector3d twist = inverseInertiaInWorld().transform(arm.cross(direction, new Vector3d()));
        return 1.0 + direction.dot(twist.cross(arm));
    }

    private void apply(Vector3d arm, Vector3d impulse) {
        velocity.add(impulse);
        spin.add(inverseInertiaInWorld().transform(arm.cross(impulse, new Vector3d())));
    }

    private static Exit exitFor(World world, Vector3d p) {
        BlockPos cell = new BlockPos(p.x, p.y, p.z);
        if (!world.isBlockLoaded(cell)) return null;
        IBlockState state = world.getBlockState(cell);
        if (state.getMaterial() == Material.AIR) return null;
        List<AxisAlignedBB> shape = new ArrayList<>(2);
        state.addCollisionBoxToList(world, cell, new AxisAlignedBB(cell), shape, null, false);
        for (AxisAlignedBB box : shape) {
            if (inside(box, p)) return shortestWayOut(world, cell, box, p);
        }
        return null;
    }

    private static boolean inside(AxisAlignedBB box, Vector3d p) {
        return p.x >= box.minX && p.x <= box.maxX && p.y >= box.minY && p.y <= box.maxY && p.z >= box.minZ && p.z <= box.maxZ;
    }

    private static Exit shortestWayOut(World world, BlockPos cell, AxisAlignedBB box, Vector3d p) {
        EnumFacing best = null;
        double bestScore = Double.MAX_VALUE;
        for (EnumFacing side : EnumFacing.values()) {
            if (blocked(world, cell.offset(side))) continue;
            double score = distanceTo(box, p, side) - (side == EnumFacing.UP ? UP_BIAS : 0.0);
            if (score < bestScore) {
                best = side;
                bestScore = score;
            }
        }
        if (best == null) best = EnumFacing.UP;
        return new Exit(best, Math.max(0.0, distanceTo(box, p, best)));
    }

    private static double distanceTo(AxisAlignedBB box, Vector3d p, EnumFacing side) {
        switch (side) {
            case UP: return box.maxY - p.y;
            case DOWN: return p.y - box.minY;
            case EAST: return box.maxX - p.x;
            case WEST: return p.x - box.minX;
            case SOUTH: return box.maxZ - p.z;
            default: return p.z - box.minZ;
        }
    }

    private static boolean blocked(World world, BlockPos cell) {
        IBlockState state = world.getBlockState(cell);
        return state.getMaterial() != Material.AIR && state.isFullCube() && state.getCollisionBoundingBox(world, cell) != null;
    }
}
