package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.common.SnakeTrail;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import org.joml.Vector3d;

/** Client-only state of a titanoboa: trail smoothing between packets, mouth, gulp, tongue and culling box. */
public final class SerpentAnimation {
    private final TitanoboaEntity snake;

    public double lastStep;
    public final Vector3d shift = new Vector3d();
    public double prevMouth, curMouth;
    public double gulpAt = -1.0;
    public double tongueStart = -99.0, tongueLen = 0.6;
    private double nextTongue = 40.0;
    private int seenGulp;
    private int fresh;
    private AxisAlignedBB cull;

    SerpentAnimation(TitanoboaEntity snake) { this.snake = snake; }

    AxisAlignedBB cullBox() { return cull; }

    /** a trail packet arrived: full copy or delta */
    public void receive(byte kind, byte[] data) {
        SnakeTrail trail = snake.trail;
        PacketBuffer b = new PacketBuffer(Unpooled.wrappedBuffer(data));
        Vector3d old = trail.size() > 0 ? trail.lead().pos() : null;
        if (kind != 0) trail.readFull(b);
        else if (!trail.readDelta(b)) return;
        Vector3d now = trail.lead().pos();
        lastStep = 0.0;
        shift.zero();
        trail.front = null;
        if (old != null) {
            double d = old.distance(now);
            if (kind == 3) shift.set(old).sub(now);
            else if (d < 2.0) {
                if (kind == 2) {
                    lastStep = -d;
                    trail.front = old;
                } else {
                    lastStep = d;
                }
            }
        }
        fresh = 2;
    }

    void tick() {
        SnakeTrail trail = snake.trail;
        if (--fresh <= 0) {
            lastStep = 0.0;
            shift.zero();
            trail.front = null;
        }
        if (trail.size() > 1) {
            snake.alignHitboxes();
            updateCullBox();
        }
        prevMouth = curMouth;
        curMouth += (snake.mouthTarget() - curMouth) * 0.35;
        int g = snake.getDataManager().get(TitanoboaEntity.D_GULP);
        if (g != seenGulp) {
            if (seenGulp != 0 || snake.ticksExisted > 5) gulpAt = snake.ticksExisted;
            seenGulp = g;
        }
        if (snake.ticksExisted >= nextTongue && !snake.isDefeated()) {
            tongueStart = snake.ticksExisted;
            tongueLen = 10 + snake.getRNG().nextInt(8);
            nextTongue = snake.ticksExisted + tongueLen + (curMouth > 0.3 ? 15 : 30) + snake.getRNG().nextInt(60);
        }
        if (!snake.isDefeated() && snake.moving() && trail.size() > 1) ArachnidMod.proxy.snakeTick(snake);
    }

    private void updateCullBox() {
        double minX = 1.0E9, minY = 1.0E9, minZ = 1.0E9, maxX = -1.0E9, maxY = -1.0E9, maxZ = -1.0E9;
        for (SnakeTrail.Pt p : snake.trail.pts) {
            minX = Math.min(minX, p.x); minY = Math.min(minY, p.y); minZ = Math.min(minZ, p.z);
            maxX = Math.max(maxX, p.x); maxY = Math.max(maxY, p.y); maxZ = Math.max(maxZ, p.z);
        }
        cull = new AxisAlignedBB(minX - 2.5, minY - 2.5, minZ - 2.5, maxX + 2.5, maxY + 2.5, maxZ + 2.5);
    }
}
