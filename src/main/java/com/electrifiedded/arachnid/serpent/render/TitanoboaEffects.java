package com.electrifiedded.arachnid.serpent.render;

import com.electrifiedded.arachnid.client.ClientEvents;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Vector3d;

public final class TitanoboaEffects {
    private TitanoboaEffects() {}

    public static void receive(int id, byte kind, byte[] data) {
        World w = Minecraft.getMinecraft().world;
        if (w == null) return;
        Entity e = w.getEntityByID(id);
        if (e instanceof TitanoboaEntity) ((TitanoboaEntity) e).animation.receive(kind, data);
    }

    public static void tick(TitanoboaEntity e) {
        Minecraft mc = Minecraft.getMinecraft();
        World level = e.world;
        Entity view = mc.getRenderViewEntity();
        if (view == null) return;
        double cx = view.posX, cy = view.posY + view.getEyeHeight(), cz = view.posZ;
        Vector3d near = e.closestSpinePoint(cx, cy, cz);
        if (near == null) return;
        double d = near.distance(cx, cy, cz);
        if (d < 16.0) ClientEvents.addShake(0.22 * (1.0 - d / 16.0));
        if (e.slitherCd-- <= 0) {
            e.slitherCd = 22 + e.getRNG().nextInt(6);
            level.playSound(near.x, near.y, near.z, ModSounds.SNAKE_SLITHER(), SoundCategory.HOSTILE, 1.8F, 0.85F + e.getRNG().nextFloat() * 0.2F, false);
            BlockPos bp = new BlockPos(near.x, near.y - 1.7, near.z);
            IBlockState st = level.getBlockState(bp);
            if (st.getMaterial() != Material.AIR)
                level.playSound(near.x, near.y, near.z, st.getBlock().getSoundType(st, level, bp, null).getStepSound(), SoundCategory.HOSTILE, 0.7F, 0.5F, false);
        }
        if (d < 48.0) {
            Vector3d c = new Vector3d();
            Vector3d u = new Vector3d();
            for (int k = 0; k < 2; k++) {
                double s = e.getRNG().nextDouble() * e.rig.bodyLen;
                double a = e.trail.avail(s);
                e.trail.pos(s, c);
                e.trail.up(s, u);
                Vector3d belly = new Vector3d(c).fma(-a - 0.2, u);
                IBlockState st = level.getBlockState(new BlockPos(belly.x, belly.y, belly.z));
                if (st.getMaterial() == Material.AIR) continue;
                level.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                        belly.x + (e.getRNG().nextDouble() - 0.5) * a, belly.y + 0.25 * u.y + 0.1, belly.z + (e.getRNG().nextDouble() - 0.5) * a,
                        (e.getRNG().nextDouble() - 0.5) * 0.2, 0.08, (e.getRNG().nextDouble() - 0.5) * 0.2, Block.getStateId(st));
            }
        }
    }
}
