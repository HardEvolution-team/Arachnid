package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.brain.SnakeBrain;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;

/** Smashes the breakable blocks the body moves through: the whole head every tick, the rest a few spots at a time. */
final class ObstacleCrusher {
    private final TitanoboaEntity snake;
    private double cursor;
    private final Vector3d center = new Vector3d();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    ObstacleCrusher(TitanoboaEntity snake) { this.snake = snake; }

    void tick() {
        for (double s = 0.0; s <= snake.rig.headLen + 0.5; s++) crushAt(s);
        for (int k = 0; k < 4; k++) {
            cursor = (cursor + 1.7) % snake.rig.bodyLen;
            crushAt(cursor);
        }
    }

    private void crushAt(double s) {
        World world = snake.world;
        Vector3d c = snake.brain.bodyCenter(s, center);
        double r = snake.brain.bodyRadius(s) + 0.2;
        int x0 = MathHelper.floor(c.x - r), x1 = MathHelper.floor(c.x + r);
        int y0 = MathHelper.floor(c.y - r), y1 = MathHelper.floor(c.y + r);
        int z0 = MathHelper.floor(c.z - r), z1 = MathHelper.floor(c.z + r);
        for (int y = y0; y <= y1; y++)
            for (int z = z0; z <= z1; z++)
                for (int x = x0; x <= x1; x++) {
                    double dx = Math.max(x - c.x, Math.max(0.0, c.x - (x + 1)));
                    double dy = Math.max(y - c.y, Math.max(0.0, c.y - (y + 1)));
                    double dz = Math.max(z - c.z, Math.max(0.0, c.z - (z + 1)));
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    pos.setPos(x, y, z);
                    if (SnakeBrain.breakable(world.getBlockState(pos))) world.destroyBlock(pos.toImmutable(), false);
                }
    }
}
