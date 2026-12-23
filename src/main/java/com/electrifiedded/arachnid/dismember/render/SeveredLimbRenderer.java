package com.electrifiedded.arachnid.dismember.render;

import com.electrifiedded.arachnid.dismember.SeveredLimbEntity;
import java.nio.FloatBuffer;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;

/** Severed limb: the owner's skinned arm/leg (+ overlay layer) with a bloody stump cap. */
public class SeveredLimbRenderer extends Render<SeveredLimbEntity> {
    static final ResourceLocation STUMP = new ResourceLocation("minecraft", "textures/blocks/redstone_block.png");
    static ModelPlayer wide, slim;
    static final FloatBuffer FB = GLAllocation.createDirectFloatBuffer(16);

    public SeveredLimbRenderer(RenderManager m) {
        super(m);
        shadowSize = 0.18F;
    }

    static final class Skin {
        final ResourceLocation tex;
        final boolean slim;
        Skin(ResourceLocation tex, boolean slim) { this.tex = tex; this.slim = slim; }
    }

    static Skin skin(UUID id) {
        NetHandlerPlayClient conn = Minecraft.getMinecraft().getConnection();
        NetworkPlayerInfo info = id != null && conn != null ? conn.getPlayerInfo(id) : null;
        if (info != null) return new Skin(info.getLocationSkin(), "slim".equals(info.getSkinType()));
        if (id != null) return new Skin(DefaultPlayerSkin.getDefaultSkin(id), "slim".equals(DefaultPlayerSkin.getSkinType(id)));
        return new Skin(DefaultPlayerSkin.getDefaultSkinLegacy(), false);
    }

    @Override
    protected ResourceLocation getEntityTexture(SeveredLimbEntity e) {
        return skin(e.owner() != null ? e.owner() : e.getUniqueID()).tex;
    }

    @Override
    public void doRender(SeveredLimbEntity e, double x, double y, double z, float yaw, float pt) {
        Skin sk = skin(e.owner() != null ? e.owner() : e.getUniqueID());
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        mulRot(e.rot(pt));
        float s = (float) SeveredLimbEntity.SCALE;
        GlStateManager.scale(-s, -s, s);
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        drawLimb(sk, e.limb());
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(e, x, y, z, yaw, pt);
    }

    static void mulRot(Quaternionf q) {
        FB.clear();
        new Matrix4f().rotation(q).get(FB);
        FB.rewind();
        GlStateManager.multMatrix(FB);
    }

    /** Draws the limb centred on the current origin, model space (1 unit = 16 px, y down). */
    static void drawLimb(Skin sk, int limb) {
        if (wide == null) {
            wide = new ModelPlayer(0.0F, false);
            slim = new ModelPlayer(0.0F, true);
        }
        ModelPlayer m = sk.slim ? slim : wide;
        ModelRenderer part, layer;
        float cx, cy, w;
        switch (limb) {
            case 1: part = m.bipedLeftArm; layer = m.bipedLeftArmwear; cx = sk.slim ? 0.5F : 1.0F; cy = 4.0F; w = sk.slim ? 3.0F : 4.0F; break;
            case 2: part = m.bipedRightArm; layer = m.bipedRightArmwear; cx = sk.slim ? -0.5F : -1.0F; cy = 4.0F; w = sk.slim ? 3.0F : 4.0F; break;
            case 4: part = m.bipedLeftLeg; layer = m.bipedLeftLegwear; cx = 0.0F; cy = 6.0F; w = 4.0F; break;
            default: part = m.bipedRightLeg; layer = m.bipedRightLegwear; cx = 0.0F; cy = 6.0F; w = 4.0F;
        }
        for (ModelRenderer p : new ModelRenderer[]{part, layer}) {
            p.rotationPointX = p.rotationPointY = p.rotationPointZ = 0.0F;
            p.rotateAngleX = p.rotateAngleY = p.rotateAngleZ = 0.0F;
            p.offsetX = p.offsetY = p.offsetZ = 0.0F;
            p.showModel = true;
            p.isHidden = false;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx / 16.0F, -cy / 16.0F, 0.0F);
        GlStateManager.color(1F, 1F, 1F, 1F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(sk.tex);
        GlStateManager.enableAlpha();
        part.render(0.0625F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        layer.render(0.0625F);
        GlStateManager.disableBlend();
        float top = (cy - 6.0F) / 16.0F - 0.00125F;
        float x0 = (cx - w / 2.0F) / 16.0F - 0.002F, x1 = (cx + w / 2.0F) / 16.0F + 0.002F;
        float z0 = -0.128125F, z1 = 0.128125F;
        Minecraft.getMinecraft().getTextureManager().bindTexture(STUMP);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        vtx(b, x0, top, z0, 0F, 0F);
        vtx(b, x1, top, z0, 1F, 0F);
        vtx(b, x1, top, z1, 1F, 1F);
        vtx(b, x0, top, z1, 0F, 1F);
        t.draw();
        GlStateManager.popMatrix();
    }

    static void vtx(BufferBuilder b, float x, float y, float z, float u, float v) {
        b.pos(x, y, z).tex(u * 0.5F, v * 0.5F).color(150, 20, 20, 255).normal(0F, -1F, 0F).endVertex();
    }
}
