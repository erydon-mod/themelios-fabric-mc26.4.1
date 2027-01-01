package com.oliver.erydonthemelios.options;

import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Collection menus keep their own font and stonework even with a complete UI pack loaded. */
public final class FamilyUi {
    public static final int INK = 0xff050505, MUTED = 0xff1f1f1f;
    public static final int IVORY = 0xfff8f3e8, BRONZE = 0xffc9ab70, FOCUS = 0xffffe8a8;
    private static final Identifier CINZEL = Identifier.fromNamespaceAndPath(Options.ID, "cinzel");
    private static final Identifier GLACIUM = surface("glacium_config_background");
    private static final Identifier NERIUM = surface("nerium_control_background");
    private static final Identifier PORTORIUM = surface("portorium_control_background");
    private static final Identifier FRAME = surface("portorium_control_frame");

    private FamilyUi() {}

    private static Identifier surface(String name) {
        return Identifier.fromNamespaceAndPath(Options.ID, "textures/gui/" + name + ".png");
    }

    public static Component text(String label) {
        return Component.literal(label).withStyle(s -> s.withFont(new FontDescription.Resource(CINZEL)));
    }
    public static Component text(Component label) {
        return label.copy().withStyle(s -> s.withFont(new FontDescription.Resource(CINZEL)));
    }
    private static Font renderer() { return Minecraft.getInstance().font; }
    public static int width(Component label) { return renderer().width(text(label)); }
    public static int width(String label) { return renderer().width(text(label)); }

    /** Measure the actual styled glyphs. A vanilla String trim uses the resource pack's font. */
    public static Component fit(String value, int limit) {
        Component label = text(value);
        if (renderer().width(label) <= limit) return label;
        int space = limit - width("…");
        if (space < 0) return text("");
        int end = value.length();
        do {
            end = value.offsetByCodePoints(end, -1);
            label = text(value.substring(0, end) + "…");
        } while (end > 0 && renderer().width(label) > limit);
        return label;
    }

    public static void background(GuiGraphicsExtractor dc, int width, int height) {
        stone(dc, NERIUM, 0, 0, width, height, 0xe6000000);
    }

    public static void panel(GuiGraphicsExtractor dc, int x, int y, int w, int h) {
        dc.fill(x - 3, y + 2, x + w + 3, y + h + 4, 0x68000000);
        sliced(dc, GLACIUM, x, y, w, h, 720, 376, 16, 8, true);
    }

    private static void stone(GuiGraphicsExtractor dc, Identifier texture, int x, int y, int w, int h, int overlay) {
        if (w < 1 || h < 1) return;
        float density = Math.min(4.0f, 1024f / Math.max(w, h));
        int sw = Math.max(1, Math.round(w * density)), sh = Math.max(1, Math.round(h * density));
        int u = Math.floorMod(x * 17 + y * 7, 1025 - sw);
        int v = Math.floorMod(x * 5 + y * 13, 1025 - sh);
        dc.blit(GuiPipeline.TEXTURED, texture, x, y, (float)u, (float)v, w, h, sw, sh, 1024, 1024);
        dc.fill(x, y, x + w, y + h, overlay);
    }

    /** Preserve the chamfer, corners and inlaid bronze at the original optical thickness. */
    private static void sliced(GuiGraphicsExtractor dc, Identifier sheet, int x, int y, int w, int h,
                               int sw, int sh, int src, int edge, boolean fill) {
        int dx = Math.min(edge, w / 2), dy = Math.min(edge, h / 2);
        for (int row = 0; row < 3; row++) {
            int top = row == 0 ? y : row == 1 ? y + dy : y + h - dy;
            int height = row == 1 ? h - 2 * dy : dy;
            int v = row == 0 ? 0 : row == 1 ? src : sh - src;
            for (int col = 0; col < 3; col++) {
                if (!fill && row == 1 && col == 1) continue;
                int left = col == 0 ? x : col == 1 ? x + dx : x + w - dx;
                int width = col == 1 ? w - 2 * dx : dx;
                int u = col == 0 ? 0 : col == 1 ? src : sw - src;
                if (width > 0 && height > 0)
                    dc.blit(GuiPipeline.TEXTURED, sheet, left, top, (float) u, (float) v, width, height,
                            col == 1 ? sw - 2 * src : src, row == 1 ? sh - 2 * src : src, sw, sh);
            }
        }
    }

    public static void control(GuiGraphicsExtractor dc, int x, int y, int w, int h, boolean hovered, boolean active) {
        stone(dc, PORTORIUM, x, y, w, h, !active ? 0x99000000 : hovered ? 0x74000000 : 0x96000000);
        sliced(dc, FRAME, x, y, w, h, 128, 80, 16, 4, false);
        if (active && hovered && w > 6 && h > 6) dc.outline(x + 2, y + 2, w - 4, h - 4, FOCUS);
    }

    public static void preview(GuiGraphicsExtractor dc, int x, int y, int w, int h) {
        stone(dc, NERIUM, x, y, w, h, 0x87000000);
        sliced(dc, FRAME, x, y, w, h, 128, 80, 16, 4, false);
    }

    public static void buttonText(GuiGraphicsExtractor dc, Component message, int x, int y, int w, int h, int color) {
        Component display = fit(message.getString(), Math.max(1, w - 8));
        int left = x + (w - renderer().width(display)) / 2;
        // Cinzel's capitals sit high inside the nominal nine-pixel line box.
        int top = y + Math.max(1, (h - 9) / 2 + (h < 18 ? 3 : 4));
        dc.pose().pushMatrix();
        dc.pose().translate(-0.5f, 0.5f);
        dc.text(renderer(), display, left, top, 0xa0000000, false);
        dc.pose().popMatrix();
        dc.text(renderer(), display, left, top, color, false);
    }

    public static void tooltip(GuiGraphicsExtractor dc, Component message, int mouseX, int mouseY) {
        var window = Minecraft.getInstance().getWindow();
        int sw = window.getGuiScaledWidth(), sh = window.getGuiScaledHeight();
        var lines = renderer().split(text(message), Math.min(280, sw - 32));
        int w = 16;
        for (var line : lines) w = Math.max(w, 16 + renderer().width(line));
        int h = lines.size() * 12 + 12;
        int x = mouseX + 10 + w < sw ? mouseX + 10 : Math.max(2, mouseX - w - 10);
        int y = mouseY + h + 12 < sh ? mouseY + 10 : Math.max(2, mouseY - h - 10);
        dc.pose().pushMatrix();
        try {
            dc.nextStratum();
            preview(dc, x, y, w, h);
            for (int i = 0; i < lines.size(); ++i)
                dc.text(renderer(), lines.get(i), x + 8, y + 10 + i * 12, IVORY, false);
        } finally {
            dc.pose().popMatrix();
        }
    }

    public static final class Button extends net.minecraft.client.gui.components.Button {
        private final boolean primary;
        public Button(int x, int y, int w, int h, Component label, boolean primary, OnPress action) {
            super(x, y, w, h, text(label), action, DEFAULT_NARRATION);
            this.primary = primary;
        }
        @Override protected void extractContents(GuiGraphicsExtractor dc) {
            boolean lit = isHighlighted();
            control(dc, getX(), getY(), width, height, lit, active);
            if (primary) dc.fill(getX()+4, getY()+4, getX()+width-4, getY()+height-4, 0x28d49328);
            buttonText(dc, getMessage(), getX(), getY(), width, height,
                    !active ? 0xffb8b0a2 : lit || primary ? FOCUS : IVORY);
        }
    }

    // J is handled by one installed provider, but the plaque belongs to the targeted block.
    private record Plaque(Identifier texture, int frameHeight, int count) {
        Plaque(String id, String name, int h, int count) {
            this(Identifier.fromNamespaceAndPath(id, "textures/gui/" + name + ".png"), h, count);
        }
    }
    private static final java.util.Map<String, Plaque> PLAQUES = java.util.Map.of(
            "erydon", new Plaque("erydon", "portorium_logo", 106, 120),
            "daedalon", new Plaque("daedalon", "daedalon-logo-gui", 91, 156),
            "botanikos", new Plaque("botanikos", "botanikos-logo-gui", 70, 152),
            "themelios", new Plaque("themelios", "themelios-logo-gui", 89, 142));

    public static void mark(GuiGraphicsExtractor dc, String id, int centerX, int top, int height) {
        var plaque = PLAQUES.get(id);
        int maxWidth = Math.round(2.6f * height);
        if (plaque == null) {
            Component name = text(Draft.title(id));
            int h = Math.min(22, height);
            int x = centerX - maxWidth / 2, y = top + (height - h) / 2;
            control(dc, x, y, maxWidth, h, false, true);
            buttonText(dc, name, x, y, maxWidth, h, FOCUS);
            return;
        }
        int fh = plaque.frameHeight();
        int f = (int) ((Util.getMillis() / 50L) % plaque.count());
        int w = Math.min(maxWidth, Math.round(height * 256f / fh));
        int h = Math.round(w * fh / 256f);
        dc.blit(GuiPipeline.TEXTURED, plaque.texture(), centerX - w / 2, top + (height - h) / 2,
                (float)((f % 8) * 256), (float)((f / 8) * fh), w, h, 256, fh, 2048, ((plaque.count()+7)/8)*fh);
    }
}
