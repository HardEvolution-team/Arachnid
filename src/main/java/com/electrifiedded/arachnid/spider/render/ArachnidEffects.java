package com.electrifiedded.arachnid.spider.render;

import com.electrifiedded.arachnid.brain.Snapshot;
import com.electrifiedded.arachnid.client.ClientEvents;
import com.electrifiedded.arachnid.client.SpiderVisual;
import com.electrifiedded.arachnid.common.Species;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;

/** Side effects of a drawn spider: footstep noise, dust and camera shake, and its silk. */
final class ArachnidEffects {
    private static final int STEP = 0, GRAB = 1, LANDING = 2;
    private static final int WRAP_LINES = 9;

    private ArachnidEffects() {}

    /** the steady ground tremor of a heavy walker */
    static void rumble(SpiderVisual visual, Species species, Vector3d camera) {
        double gait = Math.min(1.4, visual.vel.length() / species.speed);
        double nearness = 1.0 - visual.pos.distance(camera) / 30.0;
        if (nearness > 0.0 && gait * nearness > 0.03) ClientEvents.addShake(0.4 * gait * nearness);
    }

    /** consumes the foot events the gait produced since the last frame */
    static void footfalls(World world, SpiderVisual visual, boolean hidden, Vector3d camera) {
        if (visual.events.isEmpty()) return;
        double bulk = visual.scale / 9.7 * visual.species.mass;
        for (SpiderVisual.FootEvent event : visual.events) {
            if (hidden && event.type == STEP) continue;
            Vector3d at = event.pos;
            BlockPos ground = new BlockPos(at.x, at.y - 0.05, at.z);
            IBlockState state = event.block != null ? event.block : world.getBlockState(ground);
            SoundType material = state.getBlock().getSoundType(state, world, ground, null);
            double distance = at.distance(camera);
            switch (event.type) {
                case STEP:
                    float pitch = (float) MathHelper.clamp(1.1 / Math.sqrt(Math.max(0.2, bulk)), 0.5, 1.6);
                    sound(world, at, SoundEvents.ENTITY_SPIDER_STEP, 0.25 + 0.35 * bulk * event.strength, pitch);
                    if (bulk > 0.6) sound(world, at, material.getStepSound(), 0.3 * bulk, 0.6F);
                    dust(world, state, at, event.normal, (int) Math.round(2.0 + 3.0 * bulk), 0.6 + 0.4 * bulk);
                    ClientEvents.addShake(0.35 * bulk * Math.max(0.0, 1.0 - distance / 40.0));
                    break;
                case GRAB:
                    sound(world, at, material.getHitSound(), 0.6, 0.7F);
                    dust(world, state, at, event.normal, 5, 0.6);
                    break;
                case LANDING:
                    dust(world, state, at, new Vector3d(0.0, 1.0, 0.0), 18, 1.4);
                    ClientEvents.addShake(2.0 * event.strength * Math.max(0.0, 1.0 - distance / 50.0));
                    break;
                default:
                    break;
            }
        }
        visual.events.clear();
    }

    private static void sound(World world, Vector3d at, SoundEvent sound, double volume, float pitch) {
        world.playSound(at.x, at.y, at.z, sound, SoundCategory.HOSTILE, (float) volume, pitch, false);
    }

    private static void dust(World world, IBlockState state, Vector3d at, Vector3d normal, int grains, double force) {
        if (state == null || state.getMaterial() == Material.AIR) return;
        int id = Block.getStateId(state);
        for (int i = 0; i < grains; i++) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                    at.x + 0.05 * normal.x, at.y + 0.05 * normal.y, at.z + 0.05 * normal.z,
                    force * (0.3 * (Math.random() - 0.5) + 0.15 * normal.x),
                    force * (0.25 * Math.random() + 0.15 * normal.y),
                    force * (0.3 * (Math.random() - 0.5) + 0.15 * normal.z), id);
        }
    }

    /** the line back to the anchor; it sags and fades after being let go */
    static void dragline(Snapshot state, Vector3d spinneret, Vector3d anchor, Vector3d eye, double width, double seconds, int seed) {
        if (!state.silkOn && state.silkFade <= 0.0) return;
        double left = state.silkOn ? 1.0 : Math.min(1.0, state.silkFade / 6.0);
        double slack = 1.0 - left;
        SilkStrandRenderer.strand(anchor, spinneret, eye, width, anchor.distance(spinneret) * (0.015 + 0.12 * slack),
                0.05 + 0.15 * slack, seconds, seed, (float) (0.85 * left));
    }

    /** loose lines thrown around a victim being wrapped */
    static void wrap(Vector3d spinneret, Vector3d victim, Vector3d eye, double width, double seconds, int seed) {
        for (int line = 0; line < WRAP_LINES; line++) {
            Random random = new Random(seed * 131L + line);
            Vector3d end = new Vector3d(
                    0.9 * (random.nextDouble() - 0.5) + 0.08 * Math.sin(3.0 * seconds + line),
                    1.6 * (random.nextDouble() - 0.4),
                    0.9 * (random.nextDouble() - 0.5) + 0.08 * Math.cos(2.6 * seconds + line)).add(victim);
            double sag = 0.25 + 0.5 * random.nextDouble(), sway = 0.2 + 0.2 * random.nextDouble();
            SilkStrandRenderer.strand(spinneret, end, eye, 0.7 * width, sag, sway, 2.2 * seconds, seed * 977L + line, 0.6F);
        }
    }
}
