package com.targetlock.hud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.targetlock.TargetConfig;
import com.targetlock.TargetManager;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 2D overlay: corner frame, TARGET label, name and off-screen arrow. */
public final class TargetHud {
    private static float projX = 1.0F;
    private static float projY = 1.0F;
    private static float alpha = 0.0F;
    private static float arrowAngle = 0.0F;
    private static long lastNanos = System.nanoTime();

    private TargetHud() {}

    public static void captureProjection(Matrix4f projection) {
        projX = projection.m00();
        projY = projection.m11();
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        TargetConfig cfg = TargetConfig.get();
        long now = System.nanoTime();
        float dt = Math.min(0.1F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;

        Player target = TargetManager.resolve(client);
        float goal = target != null ? 1.0F : 0.0F;
        alpha = cfg.smooth ? alpha + (goal - alpha) * Math.min(1.0F, dt * 10.0F) : goal;
        // After unlocking there is nothing left to anchor to, so the overlay only fades in.
        if (target == null) return;
        if (client.options.hideGui) return;
        int a = (int) (alpha * 255.0F);
        if (a < 8) return;
        int color = (a << 24) | cfg.color;

        float partial = delta.getGameTimeDeltaPartialTick(false);
        Vec3 feet = target.getPosition(partial);
        double height = target.getBbHeight();

        Vector3f head = toCamera(client, feet.add(0, height + 0.55, 0));
        Vector3f center = toCamera(client, feet.add(0, height * 0.5, 0));
        int w = g.guiWidth();
        int h = g.guiHeight();

        if (isOnScreen(center)) {
            if (!cfg.throughWalls && !client.player.hasLineOfSight(target)) return;
            drawFrame(g, client, feet, height, color, cfg.thickness);
            if (head.z > 0.05F) {
                int x = screenX(head, w);
                int y = screenY(head, h);
                if (cfg.indicator) g.drawCenteredString(client.font, "TARGET", x, y - 10, color);
                if (cfg.showName) g.drawCenteredString(client.font, TargetManager.targetName(), x, y, (a << 24) | 0xFFFFFF);
            }
        } else if (cfg.arrow) {
            drawArrow(g, center, w, h, color, dt, cfg.smooth);
        }
    }

    /** x = right, y = up, z = forward, relative to the camera. */
    private static Vector3f toCamera(Minecraft client, Vec3 world) {
        Camera camera = client.gameRenderer.getMainCamera();
        Vector3f rel = world.subtract(camera.getPosition()).toVector3f();
        return new Vector3f(-rel.dot(camera.getLeftVector()), rel.dot(camera.getUpVector()), rel.dot(camera.getLookVector()));
    }

    private static boolean isOnScreen(Vector3f v) {
        return v.z > 0.05F && Math.abs(v.x * projX / v.z) <= 1.0F && Math.abs(v.y * projY / v.z) <= 1.0F;
    }

    private static int screenX(Vector3f v, int width) {
        return Math.round((1.0F + v.x * projX / v.z) * width / 2.0F);
    }

    private static int screenY(Vector3f v, int height) {
        return Math.round((1.0F - v.y * projY / v.z) * height / 2.0F);
    }

    private static void drawFrame(GuiGraphics g, Minecraft client, Vec3 feet, double height, int color, int t) {
        if (t <= 0) return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = feet.add((i & 1) == 0 ? -0.4 : 0.4, (i & 2) == 0 ? 0 : height + 0.1, (i & 4) == 0 ? -0.4 : 0.4);
            Vector3f v = toCamera(client, corner);
            if (v.z <= 0.05F) return;
            int x = screenX(v, g.guiWidth());
            int y = screenY(v, g.guiHeight());
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        int len = Math.max(3, Math.min(maxX - minX, maxY - minY) / 4);
        // Dark pass first so the frame stays readable on bright backgrounds.
        corners(g, minX - 1, minY - 1, maxX + 1, maxY + 1, len + 2, t + 2, color & 0xFF000000);
        corners(g, minX, minY, maxX, maxY, len, t, color);
    }

    private static void corners(GuiGraphics g, int x1, int y1, int x2, int y2, int len, int t, int c) {
        g.fill(x1, y1, x1 + len, y1 + t, c);
        g.fill(x1, y1, x1 + t, y1 + len, c);
        g.fill(x2 - len, y1, x2, y1 + t, c);
        g.fill(x2 - t, y1, x2, y1 + len, c);
        g.fill(x1, y2 - t, x1 + len, y2, c);
        g.fill(x1, y2 - len, x1 + t, y2, c);
        g.fill(x2 - len, y2 - t, x2, y2, c);
        g.fill(x2 - t, y2 - len, x2, y2, c);
    }

    private static void drawArrow(GuiGraphics g, Vector3f v, int w, int h, int color, float dt, boolean smooth) {
        // Screen-space angle: 0 = right, positive = down. A target straight behind points down.
        float x = v.x;
        float y = -v.y;
        if (v.z < 0 && Math.abs(x) < 0.01F && Math.abs(y) < 0.01F) y = 1.0F;
        float goal = (float) Math.atan2(y, x);
        float diff = (float) Math.atan2(Math.sin(goal - arrowAngle), Math.cos(goal - arrowAngle));
        arrowAngle = smooth ? arrowAngle + diff * Math.min(1.0F, dt * 14.0F) : goal;

        float cos = (float) Math.cos(arrowAngle);
        float sin = (float) Math.sin(arrowAngle);
        float scale = Math.min((w / 2.0F - 24) / Math.max(0.001F, Math.abs(cos)),
                (h / 2.0F - 24) / Math.max(0.001F, Math.abs(sin)));

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2.0F + cos * scale, h / 2.0F + sin * scale, 0);
        pose.mulPose(Axis.ZP.rotation(arrowAngle));
        triangle(g, 10, 8, color & 0xFF000000);
        triangle(g, 8, 6, color);
        pose.popPose();
    }

    /** Triangle pointing along +X, built from 1px columns. */
    private static void triangle(GuiGraphics g, int length, int half, int color) {
        for (int i = 0; i < length * 2 - 4; i++) {
            int size = Math.round(half * (1.0F - i / (float) (length * 2 - 4)));
            g.fill(-length + 4 + i, -size, -length + 5 + i, size + 1, color);
        }
    }
}
