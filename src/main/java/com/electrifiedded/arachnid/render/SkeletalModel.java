package com.electrifiedded.arachnid.render;

import com.electrifiedded.archaiclib.modern.client.MeshEmitter;
import com.electrifiedded.arachnid.common.Species;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** A spider mesh with its skeleton. Poses are written into preallocated storage (render thread only). */
public final class SkeletalModel {
    private static final Map<String, SkeletalModel> CACHE = new HashMap<>();

    public final String[] names;
    private final SkeletalMesh mesh;
    private final Map<String, Integer> byName = new HashMap<>();
    /** node indices, parents before children */
    private final int[] order;
    /** bone direction in node space, null for nodes the rig does not describe */
    private final Vector3d[] localDir;
    private final Matrix4d[] restInverse;

    private final Matrix4d[] world, joint;
    private final Quaterniond[] worldRot;
    private final Quaterniond rootRot = new Quaterniond(), local = new Quaterniond(), worldRest = new Quaterniond(),
            driven = new Quaterniond(), inverse = new Quaterniond();
    private final Vector3d dirRest = new Vector3d();

    private int[] triPart;
    private int[] projectionAxes;

    /** Writes the wanted world rotation of a node into {@code out}; false keeps the rest rotation. */
    public interface Driver {
        boolean drive(int node, Quaterniond worldRest, Vector3d dirRest, Quaterniond out);
    }

    public static SkeletalModel get(Species sp) {
        SkeletalModel m = CACHE.get(sp.id);
        if (m == null) CACHE.put(sp.id, m = new SkeletalModel(sp));
        return m;
    }

    private SkeletalModel(Species sp) {
        mesh = SkeletalMesh.load(sp.mesh);
        names = mesh.names;
        int n = names.length;
        for (int i = 0; i < n; i++) byName.put(names[i], i);

        order = new int[n];
        boolean[] done = new boolean[n];
        for (int k = 0; k < n; ) {
            int before = k;
            for (int i = 0; i < n; i++) {
                if (!done[i] && (mesh.parent[i] < 0 || done[mesh.parent[i]])) {
                    done[i] = true;
                    order[k++] = i;
                }
            }
            if (k == before) throw new IllegalStateException("arachnid: broken skeleton " + sp.mesh);
        }

        world = new Matrix4d[n];
        worldRot = new Quaterniond[n];
        for (int i = 0; i < n; i++) {
            world[i] = new Matrix4d();
            worldRot[i] = new Quaterniond();
        }
        joint = new Matrix4d[mesh.joints()];
        for (int j = 0; j < joint.length; j++) joint[j] = new Matrix4d();

        pose(new Matrix4d(), null);
        restInverse = new Matrix4d[n];
        for (int i = 0; i < n; i++) restInverse[i] = new Matrix4d(world[i]).invert();

        Map<String, double[][]> rig = sp.rig.bones();
        localDir = new Vector3d[n];
        for (int i = 0; i < n; i++) {
            double[][] ht = rig.get(names[i]);
            if (ht == null) continue;
            Vector3d head = restInverse[i].transformPosition(new Vector3d(ht[0][0], ht[0][1], ht[0][2]));
            Vector3d tail = restInverse[i].transformPosition(new Vector3d(ht[1][0], ht[1][1], ht[1][2]));
            localDir[i] = tail.sub(head).normalize();
        }
    }

    public int node(String name) {
        Integer i = byName.get(name);
        return i == null ? -1 : i;
    }

    /** @return world matrix of every node; valid until the next pose of this model */
    public Matrix4d[] pose(Matrix4d root, Driver driver) {
        root.getNormalizedRotation(rootRot);
        for (int i : order) {
            int p = mesh.parent[i];
            Matrix4d parentWorld = p < 0 ? root : world[p];
            Quaterniond parentRot = p < 0 ? rootRot : worldRot[p];
            float[] t = mesh.trs[i];
            local.set(t[3], t[4], t[5], t[6]);
            if (driver != null && localDir[i] != null) {
                worldRest.set(parentRot).mul(local);
                dirRest.set(localDir[i]).rotate(worldRest);
                if (driver.drive(i, worldRest, dirRest, driven)) {
                    inverse.set(parentRot).invert().mul(driven, local).normalize();
                }
            }
            parentWorld.mul(world[i].translationRotateScale(t[0], t[1], t[2], local.x, local.y, local.z, local.w, t[7], t[8], t[9]), world[i]);
            parentRot.mul(local, worldRot[i]).normalize();
        }
        return world;
    }

    /** Result is valid until the next skin of this model. */
    public float[][] skin(Matrix4d[] posed) {
        for (int j = 0; j < joint.length; j++) posed[mesh.jointNode[j]].mul(mesh.invBind[j], joint[j]);
        return mesh.skin(joint);
    }

    /** draw skinned mesh in current GL space */
    public void emit(float[][] sk, float r, float g, float b, float a) {
        mesh.buffer.draw(sk, mesh.uv, mesh.idx, r, g, b, a, null, null);
    }

    /** leg index of every triangle; {@code sp.legCount()} means body */
    public int[] trianglePartIds(Species sp) {
        if (triPart != null) return triPart;
        int legs = sp.legCount();
        int[] jointPart = new int[mesh.joints()];
        for (int j = 0; j < jointPart.length; j++) {
            String name = names[mesh.jointNode[j]];
            int us = name.indexOf('_');
            int li = us > 0 ? sp.legIndex(name.substring(us + 1)) : -1;
            jointPart[j] = li >= 0 ? li : legs;
        }
        int[] out = new int[mesh.idx.length / 3];
        for (int t = 0; t < out.length; t++) out[t] = jointPart[mesh.dominant[mesh.idx[t * 3]]];
        return triPart = out;
    }

    private int[] computeProjectionAxes() {
        float[] p = mesh.restPositions();
        int[] idx = mesh.idx;
        int[] axisOf = new int[idx.length / 3];
        for (int i = 0; i < idx.length; i += 3) {
            int a = idx[i] * 3, b = idx[i + 1] * 3, c = idx[i + 2] * 3;
            float ux = p[b] - p[a], uy = p[b + 1] - p[a + 1], uz = p[b + 2] - p[a + 2];
            float wx = p[c] - p[a], wy = p[c + 1] - p[a + 1], wz = p[c + 2] - p[a + 2];
            float nx = Math.abs(uy * wz - uz * wy), ny = Math.abs(uz * wx - ux * wz), nz = Math.abs(ux * wy - uy * wx);
            axisOf[i / 3] = nx >= ny && nx >= nz ? 0 : (ny >= nz ? 1 : 2);
        }
        return axisOf;
    }

    /** Projection axes depend only on the rest mesh, not on pose or camouflage. */
    public void drawProjected(float[][] sk, int[] parts, boolean[] use, double tile, float r, float g, float b, float a) {
        if (projectionAxes == null) projectionAxes = computeProjectionAxes();
        float[] p = mesh.restPositions();
        int[] axes = projectionAxes;
        MeshEmitter.trianglesUv(sk[0], sk[1], mesh.idx, r, g, b, a, t -> use[parts[t]], (t, c, v, out) -> {
            double px = p[v * 3] * tile, py = p[v * 3 + 1] * tile, pz = p[v * 3 + 2] * tile;
            int axis = axes[t];
            out[0] = (float) (axis == 0 ? pz : px);
            out[1] = (float) (axis == 1 ? pz : -py);
        });
    }

    /** where a point given in rest model space ends up in the pose */
    public Vector3d posedPoint(Matrix4d[] posed, int node, Vector3d modelSpaceRest) {
        Vector3d p = restInverse[node].transformPosition(new Vector3d(modelSpaceRest));
        return posed[node].transformPosition(p);
    }
}
