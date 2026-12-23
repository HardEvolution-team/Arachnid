package com.electrifiedded.arachnid.serpent;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;

/** Which player the titanoboa is after, and whether that player is within reach of its mouth. */
final class PreySelector {
    private static final double KEEP_DIST_SQ = 4096.0, NOTICE_DIST_SQ = 2304.0;

    private final TitanoboaEntity snake;
    private UUID targetId;

    PreySelector(TitanoboaEntity snake) { this.snake = snake; }

    void forget() { targetId = null; }

    /** keeps the current target, else takes whoever hit the snake, else the nearest player */
    @Nullable
    EntityPlayer pick() {
        Vector3d head = snake.snout();
        if (targetId != null) {
            EntityPlayer p = snake.world.getPlayerEntityByUUID(targetId);
            if (huntable(p) && p.getDistanceSq(head.x, head.y, head.z) < KEEP_DIST_SQ) return p;
            targetId = null;
        }
        EntityLivingBase last = snake.getRevengeTarget();
        if (last instanceof EntityPlayer && huntable((EntityPlayer) last)) {
            targetId = last.getUniqueID();
            return (EntityPlayer) last;
        }
        EntityPlayer best = null;
        double bd = NOTICE_DIST_SQ;
        for (EntityPlayer p : snake.world.playerEntities) {
            if (!huntable(p)) continue;
            double d = p.getDistanceSq(head.x, head.y, head.z);
            if (d < bd) { bd = d; best = p; }
        }
        if (best != null) targetId = best.getUniqueID();
        return best;
    }

    private static boolean huntable(EntityPlayer p) {
        return p != null && p.isEntityAlive() && !p.capabilities.isCreativeMode && !p.isSpectator();
    }

    /** @return the point inside the mouth if the player can be swallowed from there, else null */
    @Nullable
    Vector3d mouthReach(EntityPlayer p) {
        double k = snake.brain.headScale();
        Vector3d mouth = new Vector3d(snake.snout()).fma(-1.3 * k, snake.headDir());
        AxisAlignedBB bb = p.getEntityBoundingBox();
        double cx = Math.max(bb.minX, Math.min(mouth.x, bb.maxX));
        double cy = Math.max(bb.minY, Math.min(mouth.y, bb.maxY));
        double cz = Math.max(bb.minZ, Math.min(mouth.z, bb.maxZ));
        if (mouth.distance(cx, cy, cz) > 1.5 * k + 0.6) return null;
        boolean visible = clear(mouth, p.posX, p.posY + p.getEyeHeight(), p.posZ) || clear(mouth, p.posX, p.posY + 0.3, p.posZ);
        return visible ? mouth : null;
    }

    private boolean clear(Vector3d from, double x, double y, double z) {
        RayTraceResult r = snake.world.rayTraceBlocks(new Vec3d(from.x, from.y, from.z), new Vec3d(x, y, z), false, true, false);
        return r == null || r.typeOfHit != RayTraceResult.Type.BLOCK;
    }
}
