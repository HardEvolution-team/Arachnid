package com.electrifiedded.arachnid.spider.render;

import com.electrifiedded.arachnid.client.SpiderVisual;
import com.electrifiedded.arachnid.render.SkeletalModel;
import com.electrifiedded.arachnid.brain.Snapshot;
import com.electrifiedded.arachnid.common.Rig;
import com.electrifiedded.arachnid.common.Species;
import java.util.HashMap;
import java.util.Map;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Turns the gait/IK state of {@link SpiderVisual} into bone rotations. What each node is (leg segment, palp,
 * fang...) is decided once per species from its name, not on every frame.
 */
final class BoneAnimator implements SkeletalModel.Driver {
    private static final Map<String, BoneAnimator> CACHE = new HashMap<>();
    private static final byte NONE = 0, ABDOMEN = 1, ABDOMEN_TIP = 2, LEG = 3, PALP_FEMUR = 4, PALP_TIBIA = 5, CHELICERA = 6;

    private final byte[] role;
    private final int[] leg, segment;
    private final double[] palpPhase;
    private final Quaterniond swing = new Quaterniond();
    private final Vector3d want = new Vector3d(), axis = new Vector3d();

    private SpiderVisual vis;
    private double time;

    private BoneAnimator(SkeletalModel model, Species sp) {
        int n = model.names.length;
        role = new byte[n];
        leg = new int[n];
        segment = new int[n];
        palpPhase = new double[n];
        for (int i = 0; i < n; i++) {
            String name = model.names[i];
            if (name.equals("Abdomen")) role[i] = ABDOMEN;
            else if (name.equals("Abdomen_Tip")) role[i] = ABDOMEN_TIP;
            else {
                int us = name.indexOf('_');
                int li = us > 0 ? sp.legIndex(name.substring(us + 1)) : -1;
                int ci = us > 0 ? java.util.Arrays.asList(Rig.CHAIN).indexOf(name.substring(0, us)) : -1;
                if (li >= 0 && ci >= 0) {
                    role[i] = LEG;
                    leg[i] = li;
                    segment[i] = ci;
                } else if (name.startsWith("Palp_Femur_") || name.startsWith("Palp_Tibia_")) {
                    role[i] = name.startsWith("Palp_Femur_") ? PALP_FEMUR : PALP_TIBIA;
                    palpPhase[i] = name.endsWith("_L") ? 0.0 : Math.PI;
                } else if (name.startsWith("Chelicera_")) {
                    role[i] = CHELICERA;
                } else {
                    role[i] = NONE;
                }
            }
        }
    }

    static BoneAnimator of(SkeletalModel model, Species sp, SpiderVisual vis, double seconds) {
        BoneAnimator p = CACHE.get(sp.id);
        if (p == null) CACHE.put(sp.id, p = new BoneAnimator(model, sp));
        p.vis = vis;
        p.time = seconds;
        return p;
    }

    @Override
    public boolean drive(int node, Quaterniond worldRest, Vector3d dirRest, Quaterniond out) {
        double t = time;
        switch (role[node]) {
            case ABDOMEN:
                out.fromAxisAngleRad(vis.up, vis.abdYaw).mul(swing.fromAxisAngleRad(vis.right, -vis.abdPitch)).mul(worldRest);
                return true;
            case ABDOMEN_TIP:
                out.fromAxisAngleRad(vis.right, Math.sin(t * 1.7 + 0.6) * 0.04).mul(worldRest);
                return true;
            case LEG: {
                SpiderVisual.Leg l = vis.legs[leg[node]];
                want.set(l.joints[segment[node] + 1]).sub(l.joints[segment[node]]);
                if (want.lengthSquared() < 1.0E-10) return false;
                out.rotationTo(dirRest, want.normalize()).mul(worldRest);
                return true;
            }
            case PALP_FEMUR:
            case PALP_TIBIA: {
                Snapshot s = vis.snap;
                if (s == null) return false;
                axis.set(dirRest).cross(vis.up);
                if (axis.lengthSquared() < 1.0E-8) return false;
                axis.normalize();
                double angle;
                if (role[node] == PALP_TIBIA) {
                    angle = -s.threat * 0.5;
                } else {
                    double walk = Math.min(1.0, vis.vel.length() / 3.0);
                    double twitch = !s.frozen && !s.dead ? 1.0 : 0.0;
                    double ph = palpPhase[node];
                    angle = 0.15 + s.threat * 0.75 + (Math.sin(t * 9.0 + ph) * 0.18 * walk + Math.sin(t * 2.0 + ph) * 0.05) * twitch;
                }
                out.fromAxisAngleRad(axis, angle).mul(worldRest);
                return true;
            }
            case CHELICERA:
                out.fromAxisAngleRad(vis.right, -vis.fang * 0.6).mul(worldRest);
                return true;
            default:
                return false;
        }
    }
}
