package com.targetlock.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.targetlock.TargetConfig;
import com.targetlock.TargetLockClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class TargetLockScreen extends Screen {
    private static final String[] SECTIONS = {"COMBAT", "VISUALS", "KEYBINDS", "SETTINGS"};
    private static final int[] PRESETS = {0x2F7BFF, 0xFF3B3B, 0x35D66B, 0xA04DFF, 0xFFD93B, 0xFFFFFF, 0x3BE0FF};
    private static final int PANEL_W = 340;
    private static final int PANEL_H = 220;
    private static final int ROW_H = 20;

    private final List<Row> rows = new ArrayList<>();
    private final long opened = System.nanoTime();
    private KeyMapping waiting;
    private Row dragging;
    private float[] knobs = new float[0];
    private String status = "";

    public TargetLockScreen() {
        super(Component.literal("TARGET LOCK"));
    }

    private enum Kind { TOGGLE, SLIDER, KEY, BUTTON, SWATCHES, TEXT }

    private record Row(Kind kind, String label, BooleanSupplier on, Runnable action,
                       IntSupplier value, IntConsumer setter, int min, int max, KeyMapping key) {}

    private void toggle(String label, BooleanSupplier on, Runnable flip) {
        rows.add(new Row(Kind.TOGGLE, label, on, flip, null, null, 0, 0, null));
    }

    private void slider(String label, int min, int max, IntSupplier value, IntConsumer setter) {
        rows.add(new Row(Kind.SLIDER, label, null, null, value, setter, min, max, null));
    }

    private void keyRow(String label, KeyMapping key) {
        rows.add(new Row(Kind.KEY, label, null, null, null, null, 0, 0, key));
    }

    private void simple(Kind kind, String label, Runnable action) {
        rows.add(new Row(kind, label, null, action, null, null, 0, 0, null));
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        rows.clear();
        TargetConfig c = TargetConfig.get();
        switch (c.section) {
            case 0 -> {
                toggle("Enable Target Lock", () -> c.enabled, () -> c.enabled = !c.enabled);
                keyRow("Target Lock Key", TargetLockClient.lockKey);
                toggle("Show Target Name", () -> c.showName, () -> c.showName = !c.showName);
            }
            case 1 -> {
                simple(Kind.SWATCHES, "Outline Color", null);
                slider("Red", 0, 255, () -> c.color >> 16 & 255, v -> c.color = c.color & 0x00FFFF | v << 16);
                slider("Green", 0, 255, () -> c.color >> 8 & 255, v -> c.color = c.color & 0xFF00FF | v << 8);
                slider("Blue", 0, 255, () -> c.color & 255, v -> c.color = c.color & 0xFFFF00 | v);
                slider("Frame Thickness", 0, 6, () -> c.thickness, v -> c.thickness = v);
                toggle("Direction Arrow", () -> c.arrow, () -> c.arrow = !c.arrow);
                toggle("Smooth Animation", () -> c.smooth, () -> c.smooth = !c.smooth);
                toggle("Target Indicator", () -> c.indicator, () -> c.indicator = !c.indicator);
                toggle("Show Through Walls", () -> c.throughWalls, () -> c.throughWalls = !c.throughWalls);
            }
            case 2 -> {
                keyRow("Keybind Target Lock", TargetLockClient.lockKey);
                keyRow("Keybind Open Menu", TargetLockClient.menuKey);
                simple(Kind.TEXT, "Click a key, then press a new one", null);
            }
            default -> {
                simple(Kind.BUTTON, "Save configuration", () -> {
                    TargetConfig.save();
                    status = "Saved";
                });
                simple(Kind.BUTTON, "Reset settings", () -> {
                    TargetConfig.resetToDefaults();
                    TargetConfig.get().section = 3;
                    resetKey(TargetLockClient.lockKey);
                    resetKey(TargetLockClient.menuKey);
                    status = "Reset to defaults";
                    rebuild();
                });
            }
        }
        knobs = new float[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.kind == Kind.TOGGLE) knobs[i] = r.on.getAsBoolean() ? 1 : 0;
        }
    }

    private int left() { return (width - PANEL_W) / 2; }
    private int top() { return (height - PANEL_H) / 2; }
    private int contentX() { return left() + 100; }
    private int rowY(int i) { return top() + 32 + i * ROW_H; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g, mouseX, mouseY, partial);
        TargetConfig c = TargetConfig.get();
        float t = c.smooth ? Math.min(1.0F, (System.nanoTime() - opened) / 2.0e8F) : 1.0F;
        float ease = 1.0F - (1.0F - t) * (1.0F - t);

        g.pose().pushPose();
        g.pose().translate(0, (1.0F - ease) * 16, 0);

        int x = left();
        int y = top();
        int accent = 0xFF000000 | c.color;
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF0121419);
        g.fill(x, y, x + PANEL_W, y + 2, accent);
        g.fill(x, y + 24, x + 92, y + PANEL_H, 0xFF0C0E12);
        g.drawCenteredString(font, "TARGET LOCK", x + PANEL_W / 2, y + 9, accent);

        for (int i = 0; i < SECTIONS.length; i++) {
            int sy = y + 32 + i * ROW_H;
            if (i == c.section) {
                g.fill(x, sy, x + 92, sy + 16, 0xFF1C2029);
                g.fill(x, sy, x + 2, sy + 16, accent);
            }
            g.drawString(font, SECTIONS[i], x + 10, sy + 4, i == c.section ? 0xFFFFFFFF : 0xFF8A90A0);
        }

        int cx = contentX();
        int right = x + PANEL_W - 10;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = rowY(i);
            g.drawString(font, r.label, cx, ry + 4, r.kind == Kind.TEXT ? 0xFF8A90A0 : 0xFFE6E8EE);
            switch (r.kind) {
                case TOGGLE -> {
                    float goal = r.on.getAsBoolean() ? 1 : 0;
                    knobs[i] = c.smooth ? knobs[i] + (goal - knobs[i]) * 0.25F : goal;
                    g.fill(right - 28, ry + 2, right, ry + 14, goal > 0 ? accent : 0xFF3A3F4B);
                    int k = right - 27 + Math.round(knobs[i] * 16);
                    g.fill(k, ry + 3, k + 10, ry + 13, goal > 0 && c.color == 0xFFFFFF ? 0xFF333333 : 0xFFFFFFFF);
                }
                case SLIDER -> {
                    int sx = right - 100;
                    float f = (r.value.getAsInt() - r.min) / (float) (r.max - r.min);
                    g.fill(sx, ry + 7, right, ry + 9, 0xFF3A3F4B);
                    g.fill(sx, ry + 7, sx + Math.round(f * 100), ry + 9, accent);
                    g.fill(sx + Math.round(f * 100) - 2, ry + 3, sx + Math.round(f * 100) + 2, ry + 13, 0xFFFFFFFF);
                    String v = String.valueOf(r.value.getAsInt());
                    g.drawString(font, v, sx - 8 - font.width(v), ry + 4, 0xFF8A90A0);
                }
                case KEY -> {
                    String s = waiting == r.key ? "> ... <" : r.key.getTranslatedKeyMessage().getString();
                    g.fill(right - 90, ry, right, ry + 16, 0xFF252A35);
                    g.drawCenteredString(font, s, right - 45, ry + 4, waiting == r.key ? accent : 0xFFFFFFFF);
                }
                case SWATCHES -> {
                    for (int p = 0; p < PRESETS.length; p++) {
                        int px = right - (PRESETS.length - p) * 16;
                        if (PRESETS[p] == c.color) g.fill(px - 1, ry, px + 15, ry + 16, 0xFFFFFFFF);
                        g.fill(px + 1, ry + 2, px + 13, ry + 14, 0xFF000000 | PRESETS[p]);
                    }
                }
                case BUTTON -> {
                    g.fill(right - 60, ry, right, ry + 16, 0xFF252A35);
                    g.drawCenteredString(font, "OK", right - 30, ry + 4, accent);
                }
                default -> {}
            }
        }
        if (c.section == 3) g.drawString(font, status, cx, y + PANEL_H - 16, 0xFF8A90A0);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (waiting != null) {
            bind(waiting, InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        if (button != 0) return false;
        for (int i = 0; i < SECTIONS.length; i++) {
            int sy = top() + 32 + i * ROW_H;
            if (mx >= left() && mx < left() + 92 && my >= sy && my < sy + 16) {
                TargetConfig.get().section = i;
                rebuild();
                return true;
            }
        }
        int right = left() + PANEL_W - 10;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int ry = rowY(i);
            if (my < ry || my >= ry + 18 || mx < contentX() || mx > right + 4) continue;
            switch (r.kind) {
                case TOGGLE -> {
                    r.action.run();
                    TargetConfig.save();
                }
                case SLIDER -> {
                    if (mx >= right - 104) {
                        dragging = r;
                        drag(mx);
                    }
                }
                case KEY -> {
                    if (mx >= right - 90) waiting = r.key;
                }
                case SWATCHES -> {
                    int p = PRESETS.length - 1 - (int) Math.floor((right - mx) / 16);
                    if (mx < right && p >= 0 && p < PRESETS.length) {
                        TargetConfig.get().color = PRESETS[p];
                        TargetConfig.save();
                    }
                }
                case BUTTON -> {
                    if (mx >= right - 60) r.action.run();
                }
                default -> {}
            }
            return true;
        }
        return false;
    }

    private void drag(double mx) {
        int sx = left() + PANEL_W - 110;
        double f = Math.max(0, Math.min(1, (mx - sx) / 100.0));
        dragging.setter.accept(dragging.min + (int) Math.round(f * (dragging.max - dragging.min)));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return false;
        drag(mx);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) {
            dragging = null;
            TargetConfig.save();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (waiting != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) waiting = null;
            else bind(waiting, InputConstants.getKey(keyCode, scanCode));
            return true;
        }
        if (TargetLockClient.menuKey.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void bind(KeyMapping mapping, InputConstants.Key key) {
        mapping.setKey(key);
        KeyMapping.resetMapping();
        minecraft.options.save();
        waiting = null;
    }

    private void resetKey(KeyMapping mapping) {
        bind(mapping, mapping.getDefaultKey());
    }

    @Override
    public void onClose() {
        TargetConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
