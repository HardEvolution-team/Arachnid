package com.electrifiedded.arachnid.spider.render;

import java.util.Random;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;

/**
 * A silk line: a hanging, gently swinging curve drawn as a camera-facing triangle strip with two bright
 * spots running along it, plus a fainter companion filament that bellies out to one side.
 */
final class SilkStrandRenderer {
    /** shape of one line at one instant; any point of it can be asked for by its parameter 0..1 */
    private static final class Curve {
        private final Vector3d from, to, across;
        private final double drop, swing;

        Curve(Vector3d from, Vector3d to, double drop, double swing) {
            this.from = from;
            this.to = to;
            this.drop = drop;
            this.swing = swing;
            Vector3d axis = to.sub(from, new Vector3d());
            Vector3d horizontal = new Vector3d(-axis.z, 0.0, axis.x);
            this.across = horizontal.lengthSquared() > 1.0E-6 * axis.lengthSquared() ? horizontal.normalize() : new Vector3d(1.0, 0.0, 0.0);
        }

        /** 0 at both ends, 1 in the middle */
        static double arch(double u) { return u * (1.0 - u) * 4.0; }

        Vector3d at(double u, double clock, double spread) {
            double k = arch(u);
            Vector3d p = from.lerp(to, u, new Vector3d());
            p.y -= drop * k;
            return p.fma(k * (swing * Math.sin(clock + 2.5 * u) + spread), across);
        }
    }

    static void strand(Vector3d a, Vector3d b, Vector3d eye, double width, double sag, double sway, double time, long seed, float alpha) {
        double length = a.distance(b);
        if (length < 0.001 || alpha <= 0.01F) return;
        Random random = new Random(seed);
        double offset = random.nextDouble() * Math.PI * 2.0;
        double speed = 0.25 + 0.2 * random.nextDouble();
        int pieces = Math.max(8, Math.min(48, (int) (length * 4.0)));
        Curve curve = new Curve(a, b, sag, sway);
        double clock = 1.3 * time + offset;
        ribbon(curve, pieces, clock, 0.0, eye, width, frac(time * speed + offset), alpha, 1.0F);
        ribbon(curve, pieces, clock, width * 1.6, eye, width * 0.6, frac(time * speed * 1.3 + offset + 2.0), alpha * 0.45F, 0.9F);
    }

    private static double frac(double v) { return v - Math.floor(v); }

    /** brightness bump around {@code centre}, wrapping over the ends of the line */
    private static double spark(double u, double centre, double radius) {
        double d = frac(u - centre + 0.5) - 0.5;
        return Math.exp(-(d * d) / (radius * radius));
    }

    private static void ribbon(Curve curve, int pieces, double clock, double spread, Vector3d eye, double width,
                               double glint, float alpha, float tone) {
        BufferBuilder out = Tessellator.getInstance().getBuffer();
        out.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        double step = 1.0 / pieces;
        for (int i = 0; i <= pieces; i++) {
            double u = i * step;
            Vector3d here = curve.at(u, clock, spread);
            Vector3d along = curve.at(Math.min(1.0, u + step), clock, spread).sub(curve.at(Math.max(0.0, u - step), clock, spread));
            Vector3d half = along.cross(eye.sub(here, new Vector3d()));
            if (half.lengthSquared() < 1.0E-12) half.set(1.0, 0.0, 0.0);
            half.normalize(width * 0.5);
            double shine = Math.min(1.0, spark(u, glint, 0.035) + 0.6 * spark(u, glint + 0.5, 0.045));
            double ends = Math.min(1.0, 0.15 + Math.min(u, 1.0 - u) * (1.0 / 0.06));
            float light = (float) Math.min(1.0, tone * (0.82 + 0.18 * shine));
            float opacity = (float) Math.min(1.0, alpha * ends * 0.5 * (1.0 + shine));
            for (int edge = -1; edge <= 1; edge += 2) {
                out.pos(here.x + edge * half.x, here.y + edge * half.y, here.z + edge * half.z)
                        .tex((edge + 1) / 2, u)
                        .color(light, light, light * 0.97F, opacity)
                        .normal(0.0F, 1.0F, 0.0F)
                        .endVertex();
            }
        }
        Tessellator.getInstance().draw();
    }

    private SilkStrandRenderer() {}
}
