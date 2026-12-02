package com.apex.fabric.client;

import com.apex.core.Flow;
import com.apex.core.VisualConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;

/** First-person HUD: progress panel, Flow meter and the screen-space "zone" effect (vignette + light streaks). */
public final class ApexHud {
    private ApexHud() {}

    public static void render(MatrixStack ms, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        ClientState.Snapshot s = ClientState.S;
        VisualConfig c = ClientState.LOCAL;

        // The "zone" overlay is meant for the first-person view; in third person the world effect is visible instead.
        boolean firstPerson = mc.options.getPerspective().isFirstPerson();
        if (s.flowActive && s.hasFlow && c.eyesOn == 1 && firstPerson) {
            drawZoneOverlay(ms, mc, c, tickDelta);
        }

        if (!ClientState.received || mc.options.debugEnabled) return;
        drawPanel(ms, mc, s);
    }

    private static void drawPanel(MatrixStack ms, MinecraftClient mc, ClientState.Snapshot s) {
        int x = 6, y = 6;
        mc.textRenderer.drawWithShadow(ms, "Ур. " + s.level, x, y, 0xFFD966);
        y += 11;
        if (s.taskLevel > 0) {
            mc.textRenderer.drawWithShadow(ms, "Задание " + s.taskLevel + ": " + s.taskName, x, y, 0xFFFFFF);
            y += 11;
            int w = 110;
            float frac = s.taskTarget <= 0 ? 0f : Math.min(1f, s.taskProgress / s.taskTarget);
            DrawableHelper.fill(ms, x, y, x + w, y + 5, 0x88000000);
            DrawableHelper.fill(ms, x, y, x + (int) (w * frac), y + 5, 0xFF55DD77);
            mc.textRenderer.drawWithShadow(ms, (int) s.taskProgress + "/" + s.taskTarget, x + w + 5, y - 2, 0xAAAAAA);
            y += 10;
        }
        if (s.hasFlow) {
            Flow f = Flow.byIndex(s.selectedFlow);
            mc.textRenderer.drawWithShadow(ms, f.title + (s.flowActive ? " §a[ВКЛ]" : ""), x, y, 0x66CCFF);
            y += 11;
            int w = 110;
            DrawableHelper.fill(ms, x, y, x + w, y + 5, 0x88000000);
            DrawableHelper.fill(ms, x, y, x + (int) (w * Math.min(1f, s.flowMeter / 100f)), y + 5, s.flowActive ? 0xFF66E0FF : 0xFF3377AA);
        }
    }

    // ------------------------------------------------------------------ zone overlay

    private static float hash(int i, int salt) {
        int h = i * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return (h & 0xFFFF) / 65535.0F;
    }

    private static void drawZoneOverlay(MatrixStack ms, MinecraftClient mc, VisualConfig c, float td) {
        int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
        float r = c.eyeR / 255.0F, g = c.eyeG / 255.0F, b = c.eyeB / 255.0F;
        Vec3d vel = mc.player.getVelocity();
        float speed = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        float speedF = Math.max(0.25F, Math.min(1.0F, speed * 5.0F));
        float time = (mc.player.age + td);

        Matrix4f m = ms.peek().getModel();
        RenderSystem.enableBlend();
        RenderSystem.disableTexture();
        RenderSystem.disableAlphaTest();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(7, VertexFormats.POSITION_COLOR);

        // vignette: soft glow along the four screen edges, in the eye colour
        float e = Math.min(w, h) * 0.16F;
        float a = 0.38F;
        edge(bb, m, 0, 0, w, 0, w, e, 0, e, r, g, b, a, 0.0F, true);          // top
        edge(bb, m, 0, h, w, h, w, h - e, 0, h - e, r, g, b, a, 0.0F, true);  // bottom
        edge(bb, m, 0, 0, 0, h, e, h, e, 0, r, g, b, a, 0.0F, false);         // left
        edge(bb, m, w, 0, w, h, w - e, h, w - e, 0, r, g, b, a, 0.0F, false); // right

        // radial light streaks flying outward
        float cx = w / 2.0F, cy = h / 2.0F, minDim = Math.min(w, h);
        int streaks = 34;
        for (int i = 0; i < streaks; i++) {
            float ang = hash(i, 1) * 6.2831855F;
            float rate = 0.012F + hash(i, 2) * 0.02F;
            float phase = (time * rate + hash(i, 3)) % 1.0F;
            float r0 = minDim * (0.25F + phase * 0.42F);
            float len = minDim * (0.05F + 0.14F * hash(i, 4)) * (0.6F + speedF);
            float r1 = r0 + len;
            float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang);
            float px = -dy, py = dx;
            float th = 0.9F + hash(i, 5) * 1.2F;
            float alpha = (1.0F - phase) * 0.6F * speedF;
            // tail (inner end) is thin and transparent, head (outer end) is bright
            float x0 = cx + dx * r0, y0 = cy + dy * r0, x1 = cx + dx * r1, y1 = cy + dy * r1;
            bb.vertex(m, x0 - px * 0.1F, y0 - py * 0.1F, 0).color(r, g, b, 0.0F).next();
            bb.vertex(m, x0 + px * 0.1F, y0 + py * 0.1F, 0).color(r, g, b, 0.0F).next();
            bb.vertex(m, x1 + px * th, y1 + py * th, 0).color(Math.min(1f, r + 0.4F), Math.min(1f, g + 0.4F), Math.min(1f, b + 0.4F), alpha).next();
            bb.vertex(m, x1 - px * th, y1 - py * th, 0).color(Math.min(1f, r + 0.4F), Math.min(1f, g + 0.4F), Math.min(1f, b + 0.4F), alpha).next();
        }

        Tessellator.getInstance().draw();
        RenderSystem.enableAlphaTest();
        RenderSystem.enableTexture();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** One vignette strip: the first two vertices are the outer edge (alpha a), the last two the inner edge (alpha 0). */
    private static void edge(BufferBuilder bb, Matrix4f m, float x0, float y0, float x1, float y1,
                             float x2, float y2, float x3, float y3,
                             float r, float g, float b, float aOuter, float aInner, boolean unused) {
        bb.vertex(m, x0, y0, 0).color(r, g, b, aOuter).next();
        bb.vertex(m, x1, y1, 0).color(r, g, b, aOuter).next();
        bb.vertex(m, x2, y2, 0).color(r, g, b, aInner).next();
        bb.vertex(m, x3, y3, 0).color(r, g, b, aInner).next();
    }
}
