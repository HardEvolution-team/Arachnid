package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.brain.Snapshot;
import com.electrifiedded.arachnid.brain.SpiderBrain;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;

/**
 * Writes and reads everything the client needs to draw a spider; the keys are declared in {@link SpiderEntity}.
 */
final class ArachnidDataSync {
    static final int FROZEN = 1, SILK_ON = 2, DEAD = 4, WRAP_ON = 8, HOSTILE = 16;

    static void register(EntityDataManager data) {
        data.register(AbstractArachnid.D_BODY, Vec3d.ZERO);
        data.register(AbstractArachnid.D_QUAT, Vec3d.ZERO);
        data.register(AbstractArachnid.D_QUATW, 1.0F);
        data.register(AbstractArachnid.D_VEL, Vec3d.ZERO);
        data.register(AbstractArachnid.D_SILK, Vec3d.ZERO);
        data.register(AbstractArachnid.D_HEIGHT, 0.0F);
        data.register(AbstractArachnid.D_WRAP, Vec3d.ZERO);
        data.register(AbstractArachnid.D_WHIRL, 0.0F);
        data.register(AbstractArachnid.D_SPEED, 1.0F);
        data.register(AbstractArachnid.D_CAMO, 0.0F);
        data.register(AbstractArachnid.D_CROUCH, 0.0F);
        data.register(AbstractArachnid.D_THREAT, 0.0F);
        data.register(AbstractArachnid.D_LUNGE, 0.0F);
        data.register(AbstractArachnid.D_TURN, 0.0F);
        data.register(AbstractArachnid.D_MODET, 0.0F);
        data.register(AbstractArachnid.D_SILKFADE, 0.0F);
        data.register(AbstractArachnid.D_LAND, 0.0F);
        data.register(AbstractArachnid.D_MODE, (byte) 0);
        data.register(AbstractArachnid.D_FLAGS, (byte) 0);
        data.register(AbstractArachnid.D_BEHAVIOR, (byte) 0);
    }

    private static Vec3d exact(Vector3d v) { return new Vec3d(v.x, v.y, v.z); }

    /** server: publish the brain state after its tick */
    static void write(EntityDataManager data, SpiderBrain brain, boolean dead, boolean hostile) {
        data.set(AbstractArachnid.D_CAMO, (float) brain.camo);
        data.set(AbstractArachnid.D_BODY, exact(brain.pos));
        data.set(AbstractArachnid.D_QUAT, new Vec3d(brain.quat.x, brain.quat.y, brain.quat.z));
        data.set(AbstractArachnid.D_QUATW, (float) brain.quat.w);
        data.set(AbstractArachnid.D_VEL, exact(brain.vel));
        data.set(AbstractArachnid.D_SILK, exact(brain.silkAnchor));
        data.set(AbstractArachnid.D_CROUCH, (float) brain.crouch);
        data.set(AbstractArachnid.D_THREAT, (float) brain.threat);
        data.set(AbstractArachnid.D_LUNGE, (float) brain.lunge);
        data.set(AbstractArachnid.D_TURN, (float) brain.turnRate);
        data.set(AbstractArachnid.D_MODET, (float) brain.modeT);
        data.set(AbstractArachnid.D_SILKFADE, (float) brain.silkFade);
        data.set(AbstractArachnid.D_LAND, (float) brain.landImpact);
        data.set(AbstractArachnid.D_MODE, (byte) (brain.mode | brain.phase << 3));
        boolean frozen = brain.behavior == SpiderBrain.Behavior.FROZEN && brain.vel.length() < 0.05;
        data.set(AbstractArachnid.D_FLAGS, (byte) ((frozen ? FROZEN : 0) | (brain.silkOn ? SILK_ON : 0) | (dead ? DEAD : 0)
                | (brain.wrapOn ? WRAP_ON : 0) | (hostile ? HOSTILE : 0)));
        data.set(AbstractArachnid.D_WHIRL, (float) brain.whirl);
        if (brain.wrapOn) data.set(AbstractArachnid.D_WRAP, exact(brain.wrapTarget));
        data.set(AbstractArachnid.D_BEHAVIOR, (byte) brain.behavior.ordinal());
    }

    /** client: the synced state as the visual wants it */
    static Snapshot read(AbstractArachnid e) {
        EntityDataManager data = e.getDataManager();
        Snapshot s = new Snapshot();
        Vec3d b = data.get(AbstractArachnid.D_BODY);
        if (b.x == 0 && b.y == 0 && b.z == 0) s.pos.set(e.posX, e.posY + e.height / 2.0F, e.posZ);
        else s.pos.set(b.x, b.y, b.z);
        Vec3d q = data.get(AbstractArachnid.D_QUAT);
        s.quat.set(q.x, q.y, q.z, data.get(AbstractArachnid.D_QUATW));
        if (s.quat.lengthSquared() < 1.0E-6) s.quat.identity();
        Vec3d v = data.get(AbstractArachnid.D_VEL);
        s.vel.set(v.x, v.y, v.z);
        Vec3d a = data.get(AbstractArachnid.D_SILK);
        s.silkAnchor.set(a.x, a.y, a.z);
        s.scale = e.scale();
        s.hStand = e.species().standHeight(s.scale);
        s.speedMult = e.speedMult();
        s.whirl = data.get(AbstractArachnid.D_WHIRL);
        Vec3d wt = data.get(AbstractArachnid.D_WRAP);
        s.wrapTarget.set(wt.x, wt.y, wt.z);
        s.crouch = Math.max(0.0F, Math.min(1.0F, data.get(AbstractArachnid.D_CROUCH)));
        s.threat = data.get(AbstractArachnid.D_THREAT);
        s.lunge = data.get(AbstractArachnid.D_LUNGE);
        s.turnRate = data.get(AbstractArachnid.D_TURN);
        s.modeT = data.get(AbstractArachnid.D_MODET);
        s.silkFade = data.get(AbstractArachnid.D_SILKFADE);
        s.landImpact = data.get(AbstractArachnid.D_LAND);
        byte m = data.get(AbstractArachnid.D_MODE);
        s.mode = m & 7;
        s.phase = m >> 3 & 15;
        byte f = data.get(AbstractArachnid.D_FLAGS);
        s.frozen = (f & FROZEN) != 0;
        s.silkOn = (f & SILK_ON) != 0;
        s.dead = (f & DEAD) != 0 || e.isDefeated();
        s.wrapOn = (f & WRAP_ON) != 0;
        return s;
    }

    private ArachnidDataSync() {}
}
