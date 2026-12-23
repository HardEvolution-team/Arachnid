package com.electrifiedded.arachnid.dismember;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** Blood, drawn with the crack particles of a redstone block. */
public final class BloodEffects {
    private static final int RED = Block.getStateId(Blocks.REDSTONE_BLOCK.getDefaultState());

    /** a jet of drops flung towards {@code direction} (always slightly upwards) and a cloud at the wound */
    public static void spatter(WorldServer world, double x, double y, double z, Vec3d direction, int drops, double force) {
        Vec3d aim = direction.lengthSquared() < 1.0E-6 ? new Vec3d(0.0, 1.0, 0.0) : direction.normalize();
        Vec3d throwVelocity = new Vec3d(aim.x * force, Math.abs(aim.y) * force + 0.25, aim.z * force);
        for (int drop = 0; drop < drops; drop++) {
            // a count of zero makes the three offsets the particle's velocity
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, around(world, x), around(world, y), around(world, z), 0,
                    scatter(world, throwVelocity.x, 0.35 * force),
                    scatter(world, throwVelocity.y, 0.25 * force),
                    scatter(world, throwVelocity.z, 0.35 * force), 1.0, RED);
        }
        world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, y, z, drops / 2, 0.22, 0.22, 0.22, 0.12, RED);
    }

    public static void bite(WorldServer world, double x, double y, double z, Vec3d fromSpider, int drops) {
        spatter(world, x, y, z, fromSpider, drops, 0.3);
    }

    private static double around(WorldServer world, double centre) { return scatter(world, centre, 0.08); }

    private static double scatter(WorldServer world, double mean, double deviation) {
        return mean + deviation * world.rand.nextGaussian();
    }

    private BloodEffects() {}
}
