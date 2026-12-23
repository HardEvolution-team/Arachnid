package com.electrifiedded.arachnid.spider.render;

import com.electrifiedded.arachnid.client.CamouflageOverlay;
import com.electrifiedded.arachnid.client.SpiderVisual;
import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.render.SkeletalModel;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.world.WorldQuery;
import com.electrifiedded.arachnid.brain.Snapshot;
import com.electrifiedded.arachnid.common.Species;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/** CPU-skinned IK spider: SpiderVisual (client gait/IK) drives, through {@link SpiderPoser}, the bones of the original .iksm mesh. */
public class ArachnidRenderer extends Render<AbstractArachnid> {
    static final Map<String, ResourceLocation> TEX = new HashMap<>();
    static final ResourceLocation WHITE = new ResourceLocation(ArachnidMod.MODID, "textures/misc/white.png");

    public ArachnidRenderer(RenderManager m) {
        super(m);
        this.shadowSize = 1.5F;
    }

    static ResourceLocation tex(Species sp) {
        return TEX.computeIfAbsent(sp.id, k -> new ResourceLocation(ArachnidMod.MODID, sp.texture));
    }

    @Override
    protected ResourceLocation getEntityTexture(AbstractArachnid e) { return tex(e.species()); }

    @Override
    public void doRender(AbstractArachnid e, double x, double y, double z, float yaw, float pt) {
        SkeletalModel model;
        try {
            model = SkeletalModel.get(e.species());
        } catch (RuntimeException ex) {
            return; // original jar missing - lib shows the banner
        }
        if (e.view.curSnap == null) {
            e.view.curSnap = e.captureSnapshot();
            e.view.prevSnap = e.view.curSnap;
        }
        SpiderVisual vis;
        if (e.view.clientVisual instanceof SpiderVisual) {
            vis = (SpiderVisual) e.view.clientVisual;
        } else {
            vis = new SpiderVisual(new WorldQuery(e.world), e.species());
            vis.reset(Snapshot.lerp(e.view.prevSnap, e.view.curSnap, pt));
            e.view.clientVisual = vis;
        }
        double now = e.ticksExisted + pt;
        double dt = e.view.lastRenderTime < 0.0 ? 0.016 : (now - e.view.lastRenderTime) / 20.0;
        e.view.lastRenderTime = now;
        if (dt > 0.0) vis.update(dt, e.view.prevSnap, e.view.curSnap, pt);

        double ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
        double ey = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
        double ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
        Vector3d camWorld = new Vector3d(ex - x, ey - y, ez - z);
        ArachnidEffects.footfalls(e.world, vis, e.camo() > 0.3, camWorld);

        Species sp = e.species();
        double decay = e.isDefeated() ? MathHelper.clamp((e.deathTime + pt - 200.0F) / 100.0F, 0.0F, 1.0F) : 0.0;
        double ease = decay * decay * (3.0 - 2.0 * decay);
        double sink = ease * ((sp.hMin + sp.topClear) * vis.scale + 0.5);
        float camo = e.camo();
        this.shadowSize = (float) ((sp.cellar ? 0.1 : 0.16) * vis.scale * (1.0 - decay) * (1.0 - 0.8 * camo));
        if (sp.birdeater && !e.isDefeated()) ArachnidEffects.rumble(vis, sp, camWorld);

        Matrix4d root = new Matrix4d().translation(vis.pos.x - ex, vis.pos.y - ey - sink, vis.pos.z - ez).rotate(vis.quat).scale(vis.scale);
        Matrix4d[] W = model.pose(root, BoneAnimator.of(model, sp, vis, now / 20.0));
        float[][] skinned = model.skin(W);
        float shade = (float) (1.0 - 0.93 * ease);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableCull();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        bindEntityTexture(e);
        model.emit(skinned, shade, shade, shade, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(515);
        if (camo > 0.01) CamouflageOverlay.render(e, vis, model, skinned, Math.min(1.0F, camo), shade);
        if (e.hurtTime > 0 && e.deathTime < 10) {
            bindTexture(WHITE);
            model.emit(skinned, 1.0F, 0.0F, 0.0F, 0.15F);
        }
        if (!e.isDefeated()) renderSilk(e, vis, model, W, sp, new Vector3d(ex, ey, ez), camWorld, now / 20.0);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    private void renderSilk(AbstractArachnid e, SpiderVisual vis, SkeletalModel model, Matrix4d[] bones, Species sp,
                            Vector3d origin, Vector3d camWorld, double seconds) {
        Snapshot state = vis.snap;
        if (state == null || !(state.silkOn || state.silkFade > 0.0 || state.wrapOn)) return;
        Vector3d eye = camWorld.sub(origin, new Vector3d());
        double width = 0.011 * Math.sqrt(vis.scale) + 0.004;
        int tip = model.node("Abdomen_Tip");
        Vector3d spinneret = tip >= 0 ? model.posedPoint(bones, tip, sp.rig.tail("Abdomen_Tip", 1.0))
                : new Vector3d(vis.spinneret()).sub(origin);
        bindTexture(WHITE);
        GlStateManager.disableLighting();
        ArachnidEffects.dragline(state, spinneret, new Vector3d(state.silkAnchor).sub(origin), eye, width, seconds, e.getEntityId());
        if (state.wrapOn) {
            ArachnidEffects.wrap(spinneret, new Vector3d(state.wrapTarget).sub(origin), eye, width, seconds, e.getEntityId());
        }
        GlStateManager.enableLighting();
    }
}
