package com.electrifiedded.arachnid.client;

import com.electrifiedded.arachnid.render.SkeletalModel;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.world.WorldQuery;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Vector3d;

/** Wolf spider camouflage: the blocks under each foot and under the body are projected onto that part of the mesh. */
public final class CamouflageOverlay {
    private static final Map<SpiderVisual, Patches> PATCHES = new WeakHashMap<>();

    /** what each part of one spider currently wears; a part keeps its last look while its foot is in the air */
    private static final class Patches {
        final BlockLook[] looks;
        private final IBlockState[] states;
        private final BlockPos[] places;

        Patches(int parts) {
            looks = new BlockLook[parts];
            states = new IBlockState[parts];
            places = new BlockPos[parts];
        }

        void sample(int part, World world, IBlockState state, BlockPos pos) {
            if (state == states[part] && pos.equals(places[part])) return;
            states[part] = state;
            places[part] = pos;
            BlockLook look = BlockLook.of(world, state, pos);
            if (look != null) looks[part] = look;
        }

        /** a part that never found a block borrows the body's look, or any other */
        void fillGaps() {
            BlockLook body = looks[looks.length - 1];
            BlockLook spare = body != null ? body : Arrays.stream(looks).filter(Objects::nonNull).findFirst().orElse(null);
            for (int i = 0; i < looks.length; i++) {
                if (looks[i] == null) looks[i] = spare;
            }
        }
    }

    public static void render(AbstractArachnid spider, SpiderVisual visual, SkeletalModel model, float[][] skinned, float alpha, float shade) {
        int body = visual.legs.length;
        Patches patches = PATCHES.computeIfAbsent(visual, v -> new Patches(body + 1));
        sampleFeet(spider.world, visual, patches);
        sampleBody(spider.world, visual, patches, body);
        patches.fillGaps();

        int[] triangleParts = model.trianglePartIds(visual.species);
        boolean[] drawn = new boolean[body + 1];
        for (int first = 0; first <= body; first++) {
            BlockLook look = patches.looks[first];
            if (drawn[first] || look == null) continue;
            boolean[] batch = new boolean[body + 1];
            for (int part = first; part <= body; part++) {
                if (drawn[part] || !look.matches(patches.looks[part])) continue;
                batch[part] = drawn[part] = true;
            }
            Minecraft.getMinecraft().getTextureManager().bindTexture(look.texture);
            model.drawProjected(skinned, triangleParts, batch, visual.scale * 2.0,
                    look.red * shade, look.green * shade, look.blue * shade, alpha);
        }
    }

    private static void sampleFeet(World world, SpiderVisual visual, Patches patches) {
        for (int i = 0; i < visual.legs.length; i++) {
            SpiderVisual.Leg leg = visual.legs[i];
            if (!leg.planted || leg.footBlock == null || leg.footBlock.getMaterial() == Material.AIR) continue;
            // a little into the surface, against its normal
            BlockPos under = new BlockPos(leg.foot.x - 0.1 * leg.footN.x, leg.foot.y - 0.1 * leg.footN.y, leg.foot.z - 0.1 * leg.footN.z);
            patches.sample(i, world, leg.footBlock, under);
        }
    }

    private static void sampleBody(World world, SpiderVisual visual, Patches patches, int part) {
        Vector3d down = visual.up.negate(new Vector3d());
        WorldQuery.Hit hit = new WorldQuery(world).raycast(new Vector3d(visual.pos), down, 2.0 * visual.hStand + 2.0);
        if (hit == null) return;
        BlockPos pos = new BlockPos(hit.cx(), hit.cy(), hit.cz());
        patches.sample(part, world, world.getBlockState(pos), pos);
    }

    public static void clear() {
        BlockLook.forget();
        PATCHES.clear();
    }

    private CamouflageOverlay() {}
}
