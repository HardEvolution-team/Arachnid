package com.electrifiedded.arachnid.serpent.render;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.render.SkeletalMesh;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import com.electrifiedded.arachnid.common.SnakeRig;
import com.electrifiedded.arachnid.common.SnakeTrail;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/** Skins the original titanoboa .iksm along the synced body trail (CPU skinning, per-joint world light). */
public class TitanoboaRenderer extends Render<TitanoboaEntity> {
    static final ResourceLocation TEX = new ResourceLocation(ArachnidMod.MODID, "textures/entity/titanoboa.png");
    static final ResourceLocation WHITE = new ResourceLocation(ArachnidMod.MODID, "textures/misc/white.png");
    private static final String MESH = "/assets/arachnid/rig/titanoboa.iksm";

    private Body body;

    public TitanoboaRenderer(RenderManager m) {
        super(m);
        this.shadowSize = 0.0F;
    }

    @Override
    protected ResourceLocation getEntityTexture(TitanoboaEntity e) { return TEX; }

    @Override
    public void doRender(TitanoboaEntity e, double x, double y, double z, float yaw, float pt) {
        if (e.trail.size() < 3) return;
        if (body == null) {
            try {
                body = new Body(SkeletalMesh.load(MESH), e.rig);
            } catch (RuntimeException ex) {
                return; // original jar missing - lib shows the banner
            }
        }
        Body b = body;
        boolean dead = e.isDefeated();
        double decay = dead ? MathHelper.clamp((e.deathTime + pt - 300.0F) / 100.0F, 0.0F, 1.0F) : 0.0;
        double ease = decay * decay * (3.0 - 2.0 * decay);
        b.pose(e, pt, ease * 3.2);
        float[][] sk = b.mesh.skin(b.joints);
        float shade = (float) (1.0 - 0.9 * ease);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableCull();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        bindTexture(TEX);
        b.draw(sk, shade, shade, shade, 1.0F);
        if (e.hurtTime > 0 && e.deathTime < 10) {
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
            GlStateManager.depthFunc(515);
            bindTexture(WHITE);
            b.draw(sk, 1.0F, 0.0F, 0.0F, 0.15F);
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
        }
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    /** Mesh, rest pose and the per-frame storage of the snake body; shared by all snakes (render thread only). */
    private static final class Body {
        final SkeletalMesh mesh;
        final SnakeRig rig;
        /** joint matrices handed to skinning; several entries may point at the same matrix */
        final Matrix4d[] joints;
        private final int[] light;
        private final Matrix4d[] restInverse;
        private final Vector3d headLateral = new Vector3d();

        private final Matrix4d[] spine;
        private final Vector3d[] points;
        private final double[] arc;
        private final Matrix4d jaw = new Matrix4d(), tongue1 = new Matrix4d(), tongue2 = new Matrix4d();
        private final Vector3d up = new Vector3d(), xa = new Vector3d(), ya = new Vector3d(), za = new Vector3d();
        private final BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();

        /** width multiplier of the lump (prey) travelling down the body; {@code bulgeAt < 0} = none */
        private double bulgeAt, bulgeSize;

        Body(SkeletalMesh mesh, SnakeRig rig) {
            this.mesh = mesh;
            this.rig = rig;
            int bones = rig.spine + 1;
            restInverse = new Matrix4d[bones];
            spine = new Matrix4d[bones];
            for (int j = 0; j < bones; j++) {
                double[] h = rig.head[j], t = rig.tail[j];
                Vector3d x = new Vector3d(t[0] - h[0], t[1] - h[1], t[2] - h[2]).normalize();
                Vector3d y = new Vector3d(0.0, 1.0, 0.0).fma(-x.y, x).normalize();
                Vector3d z = new Vector3d(x).cross(y);
                restInverse[j] = new Matrix4d(x.x, x.y, x.z, 0.0, y.x, y.y, y.z, 0.0, z.x, z.y, z.z, 0.0, h[0], h[1], h[2], 1.0).invert();
                spine[j] = new Matrix4d();
                headLateral.set(z);
            }
            points = new Vector3d[bones + 1];
            arc = new double[bones + 1];
            for (int j = 0; j <= bones; j++) points[j] = new Vector3d();
            for (int j = 0; j < bones; j++) arc[j] = rig.sStart[j];
            arc[bones] = rig.sEnd[rig.spine];
            joints = new Matrix4d[mesh.joints()];
            light = new int[mesh.joints()];
        }

        void draw(float[][] sk, float r, float g, float b, float a) {
            mesh.buffer.draw(sk, mesh.uv, mesh.idx, r, g, b, a, light, mesh.dominant);
        }

        private double bulge(double s) {
            if (bulgeAt < 0.0) return 1.0;
            double d = (s - bulgeAt) / 2.4;
            return 1.0 + bulgeSize * Math.exp(-d * d);
        }

        /** fills {@link #joints} and the light of every joint, relative to the interpolated entity position */
        void pose(TitanoboaEntity e, float pt, double sink) {
            SnakeTrail trail = e.trail;
            boolean dead = e.isDefeated();
            double now = e.ticksExisted + pt;
            double ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
            double ey = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
            double ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
            double slide = dead ? 0.0 : (1.0F - pt) * e.animation.lastStep;

            bulgeAt = e.animation.gulpAt >= 0.0 ? rig.headLen + Math.max(0.0, now - e.animation.gulpAt - 6.0) / 20.0 * 3.2 : -99.0;
            bulgeSize = 0.55;
            if (bulgeAt > rig.bodyLen * 0.8) bulgeAt = -99.0;
            int digest = e.swallow.progress();
            if (digest >= 0 && !dead) {
                double t = digest + pt;
                bulgeAt = e.swallow.arcAt(t);
                bulgeSize = 0.6 - 0.4 * Math.min(1.0, t / e.swallow.duration());
            }

            int bones = rig.spine + 1;
            for (int j = 0; j <= bones; j++) {
                double s = arc[j];
                double room = trail.avail(s + slide);
                double radius = Math.min(room, rig.modelRadius(s)) * bulge(s);
                trail.pos(s + slide, points[j]).fma(-(room - radius), trail.up(s + slide, up))
                        .sub(ex, ey + sink, ez).fma(dead ? 0.0 : 1.0F - pt, e.animation.shift);
            }
            double headRoom = 99.0;
            for (double s = 0.0; s <= rig.headLen; s += 0.5) headRoom = Math.min(headRoom, trail.avail(s + slide));

            for (int j = 0; j < bones; j++) {
                Vector3d a = points[j], b = points[j + 1];
                b.sub(a, xa);
                if (xa.lengthSquared() < 1.0E-10) trail.tangent(arc[j] + slide, 0.8, xa);
                else xa.normalize();
                double mid = (arc[j] + arc[j + 1]) * 0.5;
                trail.up(mid + slide, up);
                ya.set(up).fma(-up.dot(xa), xa);
                if (ya.lengthSquared() < 1.0E-6) {
                    boolean flat = Math.abs(xa.y) < 0.9;
                    ya.set(flat ? 0.0 : 1.0, flat ? 1.0 : 0.0, 0.0).fma(-(flat ? xa.y : xa.x), xa);
                }
                ya.normalize();
                xa.cross(ya, za);
                double room = j == rig.spine ? headRoom : trail.avail(mid + slide);
                double girth = Math.min(1.0, room / rig.radius[j]) * bulge(mid);
                double scale = rig.SCALE;
                spine[j].set(xa.x, xa.y, xa.z, 0.0, ya.x, ya.y, ya.z, 0.0, za.x, za.y, za.z, 0.0, a.x, a.y, a.z, 1.0)
                        .scale(scale, scale * girth, scale * girth).mul(restInverse[j]);
                lightPos.setPos(MathHelper.floor(ex + (a.x + b.x) * 0.5), MathHelper.floor(ey + (a.y + b.y) * 0.5 + 0.3),
                        MathHelper.floor(ez + (a.z + b.z) * 0.5));
                if (j < joints.length) {
                    joints[j] = spine[j];
                    light[j] = e.world.isBlockLoaded(lightPos) ? e.world.getCombinedLight(lightPos, 0) : 0;
                }
            }
            poseJawAndTongue(e, dead, now, pt);
        }

        /** joints after the spine: lower jaw and the two tongue segments */
        private void poseJawAndTongue(TitanoboaEntity e, boolean dead, double now, float pt) {
            int head = rig.spine;
            double mouth = dead ? 0.25 : e.animation.prevMouth + (e.animation.curMouth - e.animation.prevMouth) * pt;
            jaw.set(joints[head]).translate(rig.hinge[0], rig.hinge[1], rig.hinge[2])
                    .rotate(rig.closeAngle * (1.0 - mouth), headLateral).translate(-rig.hinge[0], -rig.hinge[1], -rig.hinge[2]);
            double f = (now - e.animation.tongueStart) / e.animation.tongueLen;
            double out = f < 0.0 || f > 1.0 || dead ? 0.0 : (f < 0.3 ? f / 0.3 : (f > 0.75 ? (1.0 - f) / 0.25 : 1.0));
            out = Math.max(0.02, out * (1.0 - Math.min(1.0, mouth * 1.4)));
            double[] root = rig.tongueRoot, mid = rig.tongueMid;
            tongue1.set(jaw).translate(root[0], root[1], root[2]).rotate(Math.sin(now * 0.9) * 0.12 * out, headLateral)
                    .scale(out).translate(-root[0], -root[1], -root[2]);
            tongue2.set(tongue1).translate(mid[0], mid[1], mid[2]).rotate(Math.sin(now * 2.3) * 0.45 * out, headLateral)
                    .translate(-mid[0], -mid[1], -mid[2]);
            for (int j = head + 1; j < joints.length; j++) {
                joints[j] = j == head + 1 ? jaw : (j == head + 2 ? tongue1 : (j == head + 3 ? tongue2 : joints[head]));
                light[j] = light[head];
            }
        }
    }
}
