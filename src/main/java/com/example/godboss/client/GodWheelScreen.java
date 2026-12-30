package com.example.godboss.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

/** The divine wheel: pick a form or a skill. Choices are sent as "/godpower act <id>" (checked again on the server). */
public class GodWheelScreen extends Screen {
    private record Slot(String id, String label, int rgb) {}

    private static final Slot[] SLOTS = {
            new Slot("form1", "PHASE 1", 0xFFD54A), new Slot("form2", "PHASE 2", 0xE8E8FF), new Slot("form0", "ORIGINAL", 0x8FE8A8),
            new Slot("spatial", "SPATIAL RIP", 0xFFC247), new Slot("beam", "CODE BEAM", 0xFFE27A), new Slot("ultimate", "ERASE EXISTENCE", 0xFFB040),
            new Slot("dragon", "CELESTIAL DRAGON", 0xFFF0B0), new Slot("punch", "AIR PUNCH", 0xFFAA66), new Slot("cosmos", "COSMOS", 0xB8A8FF),
            new Slot("worldend", "THE WORLD IS END", 0xFFFFFF), new Slot("domain", "ETERNAL HEAVEN", 0xFFE890),
            new Slot("sword", "SWORD OF COSMOS", 0xB0B0B0), new Slot("erase", "ABSOLUTE ERASURE", 0xD8D8D8),
    };

    public GodWheelScreen() { super(Component.literal("God Power")); }

    @Override public boolean isPauseScreen() { return false; }

    private float outer() { return Math.min(width, height) * 0.38F; }

    private int hovered(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - height / 2.0, dist = Math.sqrt(dx * dx + dy * dy);
        if (dist < outer() * 0.36F || dist > outer() * 1.05F) return -1;
        double ang = Math.atan2(dy, dx) + Math.PI / 2;
        if (ang < 0) ang += Math.PI * 2;
        return (int) (ang / (Math.PI * 2 / SLOTS.length)) % SLOTS.length;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        boolean dark = ClientGodState.getForm() == 2;
        g.fillGradient(0, 0, width, height, dark ? 0xAA000000 : 0x77FFF1B8, dark ? 0xCC05000F : 0x99FFFFFF);
        float cx = width / 2.0F, cy = height / 2.0F, rOut = outer(), rIn = rOut * 0.36F;
        int hover = hovered(mouseX, mouseY);
        float time = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + pt;

        g.flush();
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        double da = Math.PI * 2 / SLOTS.length;
        for (int i = 0; i < SLOTS.length; i++) {
            int rgb = SLOTS[i].rgb();
            float alpha = i == hover ? 0.92F : 0.50F;
            float grow = i == hover ? 1.06F : 1.0F;
            annulus(b, m, cx, cy, rIn, rOut * grow, i * da + 0.025, (i + 1) * da - 0.025, 12,
                    dark ? 0.08F : ((rgb >> 16) & 255) / 255F, dark ? 0.05F : ((rgb >> 8) & 255) / 255F, dark ? 0.12F : (rgb & 255) / 255F, alpha);
            annulus(b, m, cx, cy, rOut * grow, rOut * grow + 3, i * da + 0.025, (i + 1) * da - 0.025, 12,
                    ((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, 1.0F);          // glowing rim
        }
        float[] gold = dark ? new float[]{0.85F, 0.8F, 1.0F} : new float[]{1.0F, 0.85F, 0.3F};
        annulus(b, m, cx, cy, rOut * 1.10F, rOut * 1.115F, 0, Math.PI * 2, 120, gold[0], gold[1], gold[2], 0.9F);   // outer ring
        annulus(b, m, cx, cy, rIn * 0.9F, rIn * 0.93F, 0, Math.PI * 2, 80, gold[0], gold[1], gold[2], 0.9F);        // inner ring
        for (int i = 0; i < 48; i++) {                                                                                // rotating runes
            double a = i * Math.PI * 2 / 48 + time * 0.01;
            float len = i % 4 == 0 ? 0.07F : 0.035F;
            annulus(b, m, cx, cy, rOut * 1.13F, rOut * (1.13F + len), a, a + 0.03, 1, gold[0], gold[1], gold[2], 0.85F);
        }
        for (int i = 0; i < 12; i++) {                                                                                // counter-rotating inner marks
            double a = -i * Math.PI * 2 / 12 - time * 0.015;
            annulus(b, m, cx, cy, rIn * 0.55F, rIn * 0.8F, a, a + 0.05, 1, gold[0], gold[1], gold[2], 0.8F);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();

        for (int i = 0; i < SLOTS.length; i++) {
            double a = (i + 0.5) * da;
            float r = (rIn + rOut) / 2 + (i == hover ? 6 : 0);
            int x = (int) (cx + r * Math.sin(a)), y = (int) (cy - r * Math.cos(a));
            g.drawCenteredString(font, SLOTS[i].label(), x, y - 4, i == hover ? 0xFFFFFF : (dark ? 0xCFC8FF : 0x3A2A00));
        }
        GlitchText.draw(g, font, "GOD", cx, cy - 6, 2.6F, dark ? 0x000000 : 0xFFFFFF, 255, 0.22F, 3, !dark);
        if (hover >= 0) g.drawCenteredString(font, SLOTS[hover].label(), (int) cx, (int) cy + 14, dark ? 0xCFC8FF : 0x5A3A00);
        else g.drawCenteredString(font, "ESC", (int) cx, (int) cy + 14, dark ? 0x8878C0 : 0x7A6A40);
    }

    /** Annular sector from angle a0 to a1 (radians, clockwise from the top), drawn as quads. */
    private static void annulus(BufferBuilder b, Matrix4f m, float cx, float cy, float r1, float r2, double a0, double a1, int steps,
                                float red, float green, float blue, float alpha) {
        for (int s = 0; s < steps; s++) {
            double t0 = a0 + (a1 - a0) * s / steps, t1 = a0 + (a1 - a0) * (s + 1) / steps;
            b.vertex(m, cx + r1 * (float) Math.sin(t0), cy - r1 * (float) Math.cos(t0), 0).color(red, green, blue, alpha).endVertex();
            b.vertex(m, cx + r2 * (float) Math.sin(t0), cy - r2 * (float) Math.cos(t0), 0).color(red, green, blue, alpha).endVertex();
            b.vertex(m, cx + r2 * (float) Math.sin(t1), cy - r2 * (float) Math.cos(t1), 0).color(red, green, blue, alpha).endVertex();
            b.vertex(m, cx + r1 * (float) Math.sin(t1), cy - r1 * (float) Math.cos(t1), 0).color(red, green, blue, alpha).endVertex();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = hovered(mx, my);
        if (i >= 0 && button == 0 && minecraft != null && minecraft.player != null) {
            minecraft.player.connection.sendCommand("godpower act " + SLOTS[i].id());
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
