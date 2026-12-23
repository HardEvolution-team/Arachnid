package com.electrifiedded.arachnid.serpent.render;

import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;

/**
 * Client-only entity the game looks through while its player is swallowed. It hovers beside the bulge
 * and changes sides once a second, pulled in closer where blocks are in the way.
 */
final class BellyViewpoint extends Entity {
    BellyViewpoint(World world) {
        super(world);
        setSize(0.1F, 0.1F);
    }

    @Override protected void entityInit() {}
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
    @Override public float getEyeHeight() { return 0.0F; }

    /** @param jump true to appear there at once instead of gliding from the previous tick */
    void follow(TitanoboaEntity snake, int time, boolean jump) {
        double arc = snake.swallow.arcAt(time);
        Vector3d bulge = snake.spineCenter(arc, new Vector3d());
        double radius = Math.min(snake.trail.avail(arc), snake.rig.modelRadius(arc));
        Vector3d away = offset(snake, arc, radius, time);
        double wanted = away.length();
        away.div(Math.max(1.0E-6, wanted));
        double range = clearRange(snake.world, bulge, away, wanted, radius);
        moveTo(new Vector3d(bulge).fma(range, away), bulge, jump);
    }

    private static Vector3d offset(TitanoboaEntity snake, double arc, double radius, int time) {
        Vector3d forward = snake.trail.tangent(arc, 1.5, new Vector3d());
        Vector3d up = snake.trail.up(arc, new Vector3d());
        Vector3d sideways = forward.cross(up, new Vector3d());
        if (sideways.lengthSquared() < 1.0E-6) sideways.set(1.0, 0.0, 0.0);
        sideways.normalize();

        int second = time / 20;
        double within = (time % 20) / 20.0;
        double side = (second & 1) == 0 ? 1.0 : -1.0;
        // during the first 45% of the second swing over from the previous side
        double s = Math.min(1.0, within / 0.45);
        double blend = side * (2.0 * s * s * (3.0 - 2.0 * s) - 1.0);
        double orbit = 0.55 + 0.25 * within;
        double distance = 3.4 + 1.6 * radius;
        return up.mul(1.4 + 1.1 * radius)
                .fma(blend * distance * Math.cos(orbit), sideways)
                .fma(0.7 * distance * Math.sin(orbit), forward);
    }

    private static double clearRange(World world, Vector3d from, Vector3d direction, double wanted, double radius) {
        Vector3d probe = new Vector3d();
        for (double travelled = 0.5; travelled <= wanted; travelled += 0.25) {
            from.fma(travelled, direction, probe);
            BlockPos cell = new BlockPos(probe.x, probe.y, probe.z);
            AxisAlignedBB shape = world.getBlockState(cell).getCollisionBoundingBox(world, cell);
            if (shape != null) return Math.max(radius + 0.6, travelled - 0.4);
        }
        return wanted;
    }

    private void moveTo(Vector3d eye, Vector3d target, boolean jump) {
        Vector3d look = target.sub(eye, new Vector3d());
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
        // keep yaw continuous so that interpolation never spins the long way round
        if (!jump) yaw = rotationYaw + MathHelper.wrapDegrees(yaw - rotationYaw);
        if (!jump) remember();
        setPosition(eye.x, eye.y, eye.z);
        rotationYaw = yaw;
        rotationPitch = pitch;
        if (jump) remember();
    }

    private void remember() {
        prevPosX = lastTickPosX = posX;
        prevPosY = lastTickPosY = posY;
        prevPosZ = lastTickPosZ = posZ;
        prevRotationYaw = rotationYaw;
        prevRotationPitch = rotationPitch;
    }
}
