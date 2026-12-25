package com.leverfall.musichud;

import com.leverfall.musichud.core.MediaController;
import com.leverfall.musichud.core.MediaInfo;
import com.leverfall.musichud.core.MusicConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Renders the sleek MusicHUD overlay widget.
 * Author: by leverfall_
 */
public final class MusicHudRenderer {
    public static final int BASE_WIDTH = 176;
    public static final int BASE_HEIGHT = 38;
    public static final int COMPACT_HEIGHT = 24;

    private MusicHudRenderer() {}

    public static void renderHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        // Hide while inside our own config screen (the config screen renders its draggable preview)
        if (mc.screen instanceof MusicHudConfigScreen) {
            return;
        }

        MusicConfig cfg = MusicConfig.get();
        if (!cfg.enabled) {
            return;
        }

        MediaInfo info = MediaController.getCurrent();
        if (cfg.hideWhenStopped && !info.hasTrack()) {
            return;
        }

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        int height = cfg.showArtist ? BASE_HEIGHT : COMPACT_HEIGHT;
        int scaledW = Math.round(BASE_WIDTH * cfg.scale);
        int scaledH = Math.round(height * cfg.scale);

        int maxX = Math.max(0, screenW - scaledW);
        int maxY = Math.max(0, screenH - scaledH);
        int x = Math.round(cfg.posX * maxX);
        int y = Math.round(cfg.posY * maxY);

        drawWidget(graphics, mc.font, x, y, cfg.scale, cfg.opacity, cfg.showArtist, info, false);
    }

    public static int getWidgetPixelWidth(MusicConfig cfg) {
        return Math.round(BASE_WIDTH * cfg.scale);
    }

    public static int getWidgetPixelHeight(MusicConfig cfg) {
        int h = cfg.showArtist ? BASE_HEIGHT : COMPACT_HEIGHT;
        return Math.round(h * cfg.scale);
    }

    public static void drawWidget(
            GuiGraphics graphics,
            Font font,
            int x,
            int y,
            float scale,
            float opacity,
            boolean showArtist,
            MediaInfo info,
            boolean editingOutline
    ) {
        int w = BASE_WIDTH;
        int h = showArtist ? BASE_HEIGHT : COMPACT_HEIGHT;

        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().scale(scale, scale);

        int bgAlpha = Math.max(0, Math.min(255, Math.round(opacity * 255.0f)));
        int bgColor = (bgAlpha << 24) | 0x12161F;
        int borderColor = editingOutline ? 0xFF48D684 : ((Math.min(255, bgAlpha + 40) << 24) | 0x2B3345);
        int accentColor = !info.hasTrack()
                ? 0xFF6B7280
                : (info.playing() ? 0xFF48D684 : 0xFFF5B041);

        // Card background
        graphics.fill(0, 0, w, h, bgColor);

        // 1px outer border
        graphics.fill(0, 0, w, 1, borderColor);
        graphics.fill(0, h - 1, w, h, borderColor);
        graphics.fill(0, 0, 1, h, borderColor);
        graphics.fill(w - 1, 0, w, h, borderColor);

        // Left status accent strip
        graphics.fill(0, 0, 3, h, accentColor);

        // Status symbol / animated equalizer bars
        if (info.hasTrack() && info.playing()) {
            long t = System.currentTimeMillis() / 150L;
            int b1 = 4 + (int) Math.abs(Math.sin(t * 0.9) * 8);
            int b2 = 5 + (int) Math.abs(Math.sin(t * 1.3 + 1.2) * 9);
            int b3 = 4 + (int) Math.abs(Math.sin(t * 1.1 + 2.4) * 7);
            int baseLine = (h / 2) + 6;
            graphics.fill(9, baseLine - b1, 11, baseLine, accentColor);
            graphics.fill(13, baseLine - b2, 15, baseLine, accentColor);
            graphics.fill(17, baseLine - b3, 19, baseLine, accentColor);
        } else {
            String symbol = info.hasTrack() ? "||" : "[]";
            graphics.drawString(font, symbol, 9, (h - 8) / 2, accentColor, false);
        }

        int textX = 25;
        int maxTextWidth = w - textX - 8;

        String rawTitle = info.hasTrack()
                ? info.title()
                : Component.translatable("musichud.status.nothing").getString();
        String title = trimToWidth(font, rawTitle, maxTextWidth);

        if (showArtist) {
            graphics.drawString(font, title, textX, 8, 0xFFF3F4F6, true);
            String rawArtist;
            if (info.hasTrack()) {
                rawArtist = (info.artist() == null || info.artist().isBlank())
                        ? Component.translatable(info.playing() ? "musichud.status.playing" : "musichud.status.paused").getString()
                        : info.artist();
            } else {
                rawArtist = Component.translatable("musichud.by").getString();
            }
            String artist = trimToWidth(font, rawArtist, maxTextWidth);
            graphics.drawString(font, artist, textX, 21, 0xFF9CA3AF, false);
        } else {
            graphics.drawString(font, title, textX, (h - 8) / 2, 0xFFF3F4F6, true);
        }

        graphics.pose().popMatrix();
    }

    private static String trimToWidth(Font font, String text, int maxWidth) {
        if (text == null) return "";
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellW = font.width(ellipsis);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (font.width(sb.toString() + c) + ellW > maxWidth) {
                break;
            }
            sb.append(c);
        }
        return sb.append(ellipsis).toString();
    }
}
