package com.electrifiedded.arachnid.ui;

import com.google.gson.JsonObject;

/** A two-bone leg of a menu spider: walks in place under the body and is bent by two-circle inverse kinematics. */
final class CrawlerLeg {
    private final double hipX, hipY, footX, footY;
    private final double upper, lower;
    private final double upperRest, lowerRest;
    private final double elbow;
    private final double offset;
    final double kneeRestX, kneeRestY;
    final CrawlerArt.Piece thigh, shin;

    /** angles of both bones (radians) and the knee position */
    static final class Pose {
        double upperTurn, lowerTurn, kneeX, kneeY;
    }

    CrawlerLeg(JsonObject json) {
        double[] root = CrawlerArt.numbers(json, "root"), knee = CrawlerArt.numbers(json, "knee"), tip = CrawlerArt.numbers(json, "tip");
        hipX = root[0];
        hipY = root[1];
        kneeRestX = knee[0];
        kneeRestY = knee[1];
        footX = tip[0];
        footY = tip[1];
        upper = Math.hypot(kneeRestX - hipX, kneeRestY - hipY);
        lower = Math.hypot(footX - kneeRestX, footY - kneeRestY);
        upperRest = Math.atan2(kneeRestY - hipY, kneeRestX - hipX);
        lowerRest = Math.atan2(footY - kneeRestY, footX - kneeRestX);
        // which side of the hip-foot line the knee lies on in the drawing
        double cross = (footX - hipX) * (kneeRestY - hipY) - (footY - hipY) * (kneeRestX - hipX);
        elbow = cross < 0.0 ? -1.0 : 1.0;
        boolean left = "L".equals(json.get("side").getAsString());
        boolean even = json.get("idx").getAsInt() % 2 == 0;
        offset = left == even ? 0.0 : 0.5;
        thigh = new CrawlerArt.Piece(CrawlerArt.numbers(json, "prox"));
        shin = new CrawlerArt.Piece(CrawlerArt.numbers(json, "dist"));
    }

    Pose pose(double time, double stride) {
        double cycle = time * 4.0 + offset;
        cycle -= Math.floor(cycle);
        // first half: foot planted and pushed back; second half: eased swing forward, lifted
        double along, lift = 0.0;
        if (cycle < 0.5) {
            along = 1.0 - 4.0 * cycle;
        } else {
            double swing = 2.0 * cycle - 1.0;
            double eased = swing < 0.5 ? 2.0 * swing * swing : 1.0 - 2.0 * (1.0 - swing) * (1.0 - swing);
            along = 2.0 * eased - 1.0;
            lift = Math.sin(Math.PI * swing);
        }
        double plantY = footY - 0.5 * stride * along;
        double tuck = 0.15 * lift;
        return solve(footX + (hipX - footX) * tuck, plantY + (hipY - plantY) * tuck);
    }

    private Pose solve(double targetX, double targetY) {
        double dx = targetX - hipX, dy = targetY - hipY;
        double reach = Math.max(Math.abs(upper - lower) + 1.0, Math.min(upper + lower - 0.5, Math.hypot(dx, dy)));
        double cosine = (reach * reach + upper * upper - lower * lower) / (2.0 * reach * upper);
        double thighAngle = Math.atan2(dy, dx) + elbow * Math.acos(Math.max(-1.0, Math.min(1.0, cosine)));
        Pose pose = new Pose();
        pose.kneeX = hipX + upper * Math.cos(thighAngle);
        pose.kneeY = hipY + upper * Math.sin(thighAngle);
        pose.upperTurn = thighAngle - upperRest;
        pose.lowerTurn = Math.atan2(targetY - pose.kneeY, targetX - pose.kneeX) - lowerRest;
        return pose;
    }

    void drawShin(CrawlerArt art, Pose pose) {
        place(pose.kneeX, pose.kneeY, pose.lowerTurn, kneeRestX, kneeRestY);
        art.draw(shin);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    void drawThigh(CrawlerArt art, Pose pose) {
        place(hipX, hipY, pose.upperTurn, hipX, hipY);
        art.draw(thigh);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    /** pushes a matrix that moves the drawing's pivot to (x, y) and turns around it */
    private static void place(double x, double y, double turn, double pivotX, double pivotY) {
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(x, y, 0.0);
        net.minecraft.client.renderer.GlStateManager.rotate((float) Math.toDegrees(turn), 0.0F, 0.0F, 1.0F);
        net.minecraft.client.renderer.GlStateManager.translate(-pivotX, -pivotY, 0.0);
    }
}
