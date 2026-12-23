package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.world.WorldQuery;
import com.electrifiedded.arachnid.brain.SpiderBrain;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;

/** A spider's block damage on the server: biting through wooden doors and ramming walls. */
final class BlockWrecker {
    /** bites so far and time of the last one, per door; shared by all spiders */
    private static final Map<String, long[]> DOOR_BITES = new HashMap<>();
    private static final long BITE_FORGET_TICKS = 1200L, BITE_COOLDOWN_TICKS = 60L;
    private static final int CRACK_TICKS = 400;

    private final AbstractArachnid spider;
    private final Long2FloatOpenHashMap ramDamage = new Long2FloatOpenHashMap();
    private int lastRamTick;

    BlockWrecker(AbstractArachnid spider) { this.spider = spider; }

    void gnawDoor(SpiderBrain brain) {
        World world = spider.world;
        int[] c = brain.doorCell;
        if (c == null) { brain.doorResult(false, true); return; }
        BlockPos bp = new BlockPos(c[0], c[1], c[2]);
        IBlockState st = world.getBlockState(bp);
        if (!WorldQuery.isWoodenDoor(st) || st.getActualState(world, bp).getValue(BlockDoor.OPEN)
                || !ForgeEventFactory.getMobGriefingEvent(world, spider)) {
            brain.doorResult(false, true);
            return;
        }
        BlockPos lower = st.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER ? bp : bp.down();
        String key = world.provider.getDimension() + "@" + lower.toLong();
        long now = world.getTotalWorldTime();
        long[] bites = DOOR_BITES.get(key);
        if (bites != null && now - bites[1] > BITE_FORGET_TICKS) bites = null;
        if (bites != null && now - bites[1] < BITE_COOLDOWN_TICKS) { brain.doorResult(false, false); return; }
        if (bites == null) DOOR_BITES.put(key, bites = new long[]{0L, now});
        bites[0]++;
        bites[1] = now;
        spider.playSound(SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 0.9F, 1.15F + spider.getRNG().nextFloat() * 0.15F);
        if (world instanceof WorldServer)
            ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, lower.getX() + 0.5, lower.getY() + 0.6, lower.getZ() + 0.5,
                    12, 0.25, 0.4, 0.25, 0.1, Block.getStateId(st));
        boolean broken = bites[0] >= 3L;
        int stage = broken ? -1 : (int) Math.min(9L, bites[0] * 10L / 3L);
        world.sendBlockBreakProgress(doorCrackId(lower), lower, stage);
        world.sendBlockBreakProgress(doorCrackId(lower.up()), lower.up(), stage);
        if (broken) {
            DOOR_BITES.remove(key);
            world.setBlockToAir(lower);
            world.playEvent(2001, lower, Block.getStateId(st));
        }
        brain.doorResult(true, broken);
    }

    private static int doorCrackId(BlockPos p) { return 1560281088 ^ (int) (p.toLong() ^ p.toLong() >>> 32); }

    void ram(SpiderBrain brain) {
        brain.ramImpact = false;
        World world = spider.world;
        if (!(world instanceof WorldServer)) return;
        WorldServer server = (WorldServer) world;
        boolean damaged = false, broke = false;
        boolean allowed = ForgeEventFactory.getMobGriefingEvent(world, spider);
        IBlockState hit = null;
        for (int[] c : brain.ramCells) {
            BlockPos bp = new BlockPos(c[0], c[1], c[2]);
            IBlockState st = world.getBlockState(bp);
            if (st.getMaterial() == Material.AIR || st.getCollisionBoundingBox(world, bp) == Block.NULL_AABB) continue;
            if (hit == null) hit = st;
            float hard = st.getBlockHardness(world, bp);
            if (allowed && !(hard < 0.0F) && st.getBlock().canEntityDestroy(st, world, bp, spider)) {
                damaged = true;
                float dmg = ramDamage.get(bp.toLong()) + 0.5F;
                ramDamage.put(bp.toLong(), dmg);
                server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.15, Block.getStateId(st));
                if (dmg >= hard) {
                    world.sendBlockBreakProgress(crackId(bp), bp, -1);
                    world.destroyBlock(bp, true);
                    ramDamage.remove(bp.toLong());
                    broke = true;
                } else {
                    world.sendBlockBreakProgress(crackId(bp), bp, Math.min(9, (int) (dmg / Math.max(hard, 1.0E-3F) * 10.0F)));
                }
            }
        }
        if (hit != null) {
            spider.playSound(hit.getBlock().getSoundType(hit, world, spider.getPosition(), spider).getBreakSound(), 2.0F, 0.5F);
            spider.playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 1.8F, 0.5F + spider.getRNG().nextFloat() * 0.1F);
        }
        spider.playSound(ModSounds.RAVAGER_STEP, 1.6F, 0.5F);
        lastRamTick = spider.ticksExisted;
        brain.ramResult(damaged, broke);
    }

    private int crackId(BlockPos bp) { return (int) (bp.toLong() ^ bp.toLong() >>> 32) * 31 + spider.getEntityId(); }

    /** cracks of a wall the spider gave up on fade after a while */
    void expireCracks() {
        if (!ramDamage.isEmpty() && spider.ticksExisted - lastRamTick > CRACK_TICKS) clearCracks();
    }

    void clearCracks() {
        for (long k : ramDamage.keySet().toLongArray()) {
            BlockPos bp = BlockPos.fromLong(k);
            spider.world.sendBlockBreakProgress(crackId(bp), bp, -1);
        }
        ramDamage.clear();
    }
}
