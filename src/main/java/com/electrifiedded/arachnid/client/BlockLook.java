package com.electrifiedded.arachnid.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** How a block looks from above: its top texture as a repeatable image of its own, and its biome tint. */
final class BlockLook {
    private static final Map<String, Optional<ResourceLocation>> TILES = new HashMap<>();

    final ResourceLocation texture;
    final float red, green, blue;

    private BlockLook(ResourceLocation texture, int rgb) {
        this.texture = texture;
        this.red = (rgb >> 16 & 0xFF) / 255.0F;
        this.green = (rgb >> 8 & 0xFF) / 255.0F;
        this.blue = (rgb & 0xFF) / 255.0F;
    }

    /** true if both can be drawn in one pass */
    boolean matches(BlockLook other) {
        return texture.equals(other.texture)
                && Math.abs(red - other.red) + Math.abs(green - other.green) + Math.abs(blue - other.blue) < 0.02F;
    }

    static BlockLook of(World world, IBlockState state, BlockPos pos) {
        if (state == null || state.getMaterial() == Material.AIR) return null;
        Minecraft mc = Minecraft.getMinecraft();
        IBlockState shown = state;
        try {
            shown = state.getActualState(world, pos);
        } catch (RuntimeException ignored) {
            // some blocks cannot compute it away from their own position; the plain state will do
        }
        IBakedModel model = mc.getBlockRendererDispatcher().getModelForState(shown);
        List<BakedQuad> faces = model.getQuads(shown, EnumFacing.UP, 0L);
        if (faces.isEmpty()) faces = model.getQuads(shown, null, 0L);
        BakedQuad face = faces.isEmpty() ? null : faces.get(0);
        TextureAtlasSprite sprite = face == null ? model.getParticleTexture() : face.getSprite();
        if (sprite == null) return null;
        int tint = face != null && face.hasTintIndex()
                ? mc.getBlockColors().colorMultiplier(shown, world, pos, face.getTintIndex()) : -1;
        return TILES.computeIfAbsent(sprite.getIconName(), BlockLook::tile)
                .map(texture -> new BlockLook(texture, tint))
                .orElse(null);
    }

    /** the first animation frame of a sprite, made opaque, as a standalone texture */
    private static Optional<ResourceLocation> tile(String spriteName) {
        ResourceLocation name = new ResourceLocation(spriteName);
        ResourceLocation file = new ResourceLocation(name.getNamespace(), "textures/" + name.getPath() + ".png");
        Minecraft mc = Minecraft.getMinecraft();
        try (IResource resource = mc.getResourceManager().getResource(file)) {
            BufferedImage source = TextureUtil.readBufferedImage(resource.getInputStream());
            int width = source.getWidth(), height = Math.min(width, source.getHeight());
            int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
            for (int i = 0; i < pixels.length; i++) pixels[i] |= 0xFF000000;
            BufferedImage frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            frame.setRGB(0, 0, width, height, pixels, 0, width);
            return Optional.of(mc.getTextureManager().getDynamicTextureLocation("arachnid_camo", new DynamicTexture(frame)));
        } catch (IOException | RuntimeException ex) {
            return Optional.empty();
        }
    }

    static void forget() {
        TILES.values().forEach(t -> t.ifPresent(Minecraft.getMinecraft().getTextureManager()::deleteTexture));
        TILES.clear();
    }
}
