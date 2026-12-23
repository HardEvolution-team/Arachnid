package com.electrifiedded.arachnid.spider;

import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3d;

/** A burrow spider only fights near its home and walks back afterwards. */
final class BurrowGuard {
    private final AbstractArachnid spider;
    private BlockPos home;
    private boolean engaged;

    BurrowGuard(AbstractArachnid spider) { this.spider = spider; }

    void setHome(BlockPos p) { home = p.toImmutable(); }

    BlockPos home() { return home; }

    /** drops a target that is too far from the burrow */
    @Nullable
    EntityPlayer filter(@Nullable EntityPlayer target) {
        if (home == null || target == null) return target;
        double fromHome = Math.sqrt(target.getDistanceSq(home.getX() + 0.5, home.getY(), home.getZ() + 0.5));
        if (!engaged && (fromHome < 16.0 || spider.getRevengeTarget() == target)) engaged = true;
        if (engaged && fromHome > 44.0) engaged = false;
        return engaged ? target : null;
    }

    /** where to walk when there is nobody to fight; null when already there */
    @Nullable
    Vector3d returnPoint() {
        if (home == null || spider.getDistanceSq(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) < 9.0) return null;
        return new Vector3d(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
    }

    void write(NBTTagCompound tag) {
        if (home != null) tag.setLong("BurrowHome", home.toLong());
    }

    void read(NBTTagCompound tag) {
        if (tag.hasKey("BurrowHome")) home = BlockPos.fromLong(tag.getLong("BurrowHome"));
    }
}
