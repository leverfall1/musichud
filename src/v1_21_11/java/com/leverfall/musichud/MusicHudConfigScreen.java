package com.leverfall.musichud;

import com.leverfall.musichud.core.KeyNameUtil;
import com.leverfall.musichud.core.MediaController;
import com.leverfall.musichud.core.MediaInfo;
import com.leverfall.musichud.core.MusicConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Interactive Mod Menu configuration screen:
 * - Drag-and-drop HUD widget positioning directly on screen
 * - Rebind Play/Pause, Previous, and Next track hotkeys right inside Mod Menu
 * - Toggle display options, opacity, and scale
 * Author: by leverfall_
 */
public class MusicHudConfigScreen extends Screen {
    private enum KeyBindTarget {
        NONE, PLAY_PAUSE, PREVIOUS, NEXT
    }

    private final Screen parent;
    private KeyBindTarget waitingForKey = KeyBindTarget.NONE;
    private boolean draggingWidget = false;
    private double dragOffsetX = 0.0;
    private double dragOffsetY = 0.0;

    private Button playPauseBtn;
    private Button prevBtn;
    private Button nextBtn;

    public MusicHudConfigScreen(Screen parent) {
        super(Component.translatable("musichud.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        MusicConfig cfg = MusicConfig.get();

        int btnW = 148;
        int btnH = 20;
        int gapX = 8;
        int rowH = 24;
        int leftX = (this.width / 2) - btnW - (gapX / 2);
        int rightX = (this.width / 2) + (gapX / 2);
        int startY = this.height - 134;

        // Row 1: Enable + Show Artist
        addRenderableWidget(Button.builder(
                toggleLabel("musichud.enabled", cfg.enabled),
                b -> {
                    cfg.enabled = !cfg.enabled;
                    b.setMessage(toggleLabel("musichud.enabled", cfg.enabled));
                }).bounds(leftX, startY, btnW, btnH).build());

        addRenderableWidget(Button.builder(
                toggleLabel("musichud.show_artist", cfg.showArtist),
                b -> {
                    cfg.showArtist = !cfg.showArtist;
                    b.setMessage(toggleLabel("musichud.show_artist", cfg.showArtist));
                }).bounds(rightX, startY, btnW, btnH).build());

        // Row 2: Hide When Idle + Reset Position
        addRenderableWidget(Button.builder(
                toggleLabel("musichud.hide_when_stopped", cfg.hideWhenStopped),
                b -> {
                    cfg.hideWhenStopped = !cfg.hideWhenStopped;
                    b.setMessage(toggleLabel("musichud.hide_when_stopped", cfg.hideWhenStopped));
                }).bounds(leftX, startY + rowH, btnW, btnH).build());

        addRenderableWidget(Button.builder(
                Component.translatable("musichud.pos.reset"),
                b -> cfg.resetPosition()
        ).bounds(rightX, startY + rowH, btnW, btnH).build());

        // Row 3: Opacity + Scale sliders
        addRenderableWidget(new OpacitySlider(leftX, startY + rowH * 2, btnW, btnH, cfg.opacity));
        addRenderableWidget(new ScaleSlider(rightX, startY + rowH * 2, btnW, btnH, cfg.scale));

        // Row 4: Keybinds (Previous / Play-Pause / Next)
        int keyW = 96;
        int keyTotalW = keyW * 3 + gapX * 2;
        int keyStartX = (this.width - keyTotalW) / 2;
        int keyY = startY + rowH * 3;

        prevBtn = addRenderableWidget(Button.builder(
                keyLabel("musichud.key.prev", cfg.keyPrevious, KeyBindTarget.PREVIOUS),
                b -> startRebind(KeyBindTarget.PREVIOUS)
        ).bounds(keyStartX, keyY, keyW, btnH).build());

        playPauseBtn = addRenderableWidget(Button.builder(
                keyLabel("musichud.key.play_pause", cfg.keyPlayPause, KeyBindTarget.PLAY_PAUSE),
                b -> startRebind(KeyBindTarget.PLAY_PAUSE)
        ).bounds(keyStartX + keyW + gapX, keyY, keyW, btnH).build());

        nextBtn = addRenderableWidget(Button.builder(
                keyLabel("musichud.key.next", cfg.keyNext, KeyBindTarget.NEXT),
                b -> startRebind(KeyBindTarget.NEXT)
        ).bounds(keyStartX + (keyW + gapX) * 2, keyY, keyW, btnH).build());

        // Row 5: Save & Close
        addRenderableWidget(Button.builder(
                Component.translatable("musichud.done"),
                b -> {
                    MusicConfig.save();
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(parent);
                    }
                }).bounds((this.width - 180) / 2, startY + rowH * 4 + 2, 180, btnH).build());
    }

    private void startRebind(KeyBindTarget target) {
        this.waitingForKey = (this.waitingForKey == target) ? KeyBindTarget.NONE : target;
        refreshKeyButtons();
    }

    private void refreshKeyButtons() {
        MusicConfig cfg = MusicConfig.get();
        if (prevBtn != null) prevBtn.setMessage(keyLabel("musichud.key.prev", cfg.keyPrevious, KeyBindTarget.PREVIOUS));
        if (playPauseBtn != null) playPauseBtn.setMessage(keyLabel("musichud.key.play_pause", cfg.keyPlayPause, KeyBindTarget.PLAY_PAUSE));
        if (nextBtn != null) nextBtn.setMessage(keyLabel("musichud.key.next", cfg.keyNext, KeyBindTarget.NEXT));
    }

    private Component toggleLabel(String translationKey, boolean value) {
        Component state = Component.translatable(value ? "musichud.on" : "musichud.off");
        return Component.translatable(translationKey).copy().append(": ").append(state);
    }

    private Component keyLabel(String translationKey, int keyCode, KeyBindTarget target) {
        if (this.waitingForKey == target) {
            return Component.translatable("musichud.key.press");
        }
        String keyName = KeyNameUtil.getKeyName(keyCode, Component.translatable("musichud.key.unbound").getString());
        return Component.translatable(translationKey).copy().append(": ").append(keyName);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Subtle dark overlay so draggable preview stays crystal clear
        graphics.fill(0, 0, this.width, this.height, 0x770C0F16);

        MusicConfig cfg = MusicConfig.get();
        int widgetW = MusicHudRenderer.getWidgetPixelWidth(cfg);
        int widgetH = MusicHudRenderer.getWidgetPixelHeight(cfg);
        int maxX = Math.max(0, this.width - widgetW);
        int maxY = Math.max(0, this.height - widgetH);
        int wx = Math.round(cfg.posX * maxX);
        int wy = Math.round(cfg.posY * maxY);

        MediaInfo preview = MediaController.getCurrent();
        if (!preview.hasTrack()) {
            preview = new MediaInfo(
                    Component.translatable("musichud.preview.title").getString(),
                    Component.translatable("musichud.preview.artist").getString(),
                    true,
                    true
            );
        }

        // Draw live draggable widget preview
        MusicHudRenderer.drawWidget(graphics, this.font, wx, wy, cfg.scale, cfg.opacity, cfg.showArtist, preview, true);

        // Header & drag hint
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("musichud.pos.hint"), this.width / 2, 24, 0xFFCBD5E1);

        super.render(graphics, mouseX, mouseY, delta);

        // Author footer
        graphics.drawCenteredString(this.font, Component.translatable("musichud.by"), this.width / 2, this.height - 12, 0xFF48D684);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.waitingForKey != KeyBindTarget.NONE) {
            MusicConfig cfg = MusicConfig.get();
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.waitingForKey = KeyBindTarget.NONE;
                refreshKeyButtons();
                return true;
            }
            int value = (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) ? -1 : keyCode;
            switch (this.waitingForKey) {
                case PLAY_PAUSE -> cfg.keyPlayPause = value;
                case PREVIOUS -> cfg.keyPrevious = value;
                case NEXT -> cfg.keyNext = value;
                default -> {}
            }
            this.waitingForKey = KeyBindTarget.NONE;
            MusicConfig.save();
            refreshKeyButtons();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.waitingForKey == KeyBindTarget.NONE && button == 0) {
            MusicConfig cfg = MusicConfig.get();
            int widgetW = MusicHudRenderer.getWidgetPixelWidth(cfg);
            int widgetH = MusicHudRenderer.getWidgetPixelHeight(cfg);
            int maxX = Math.max(0, this.width - widgetW);
            int maxY = Math.max(0, this.height - widgetH);
            int wx = Math.round(cfg.posX * maxX);
            int wy = Math.round(cfg.posY * maxY);

            if (mouseX >= wx && mouseX <= wx + widgetW && mouseY >= wy && mouseY <= wy + widgetH) {
                this.draggingWidget = true;
                this.dragOffsetX = mouseX - wx;
                this.dragOffsetY = mouseY - wy;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingWidget && button == 0) {
            MusicConfig cfg = MusicConfig.get();
            int widgetW = MusicHudRenderer.getWidgetPixelWidth(cfg);
            int widgetH = MusicHudRenderer.getWidgetPixelHeight(cfg);
            int maxX = Math.max(1, this.width - widgetW);
            int maxY = Math.max(1, this.height - widgetH);
            cfg.posX = (float) Math.max(0.0, Math.min(1.0, (mouseX - this.dragOffsetX) / maxX));
            cfg.posY = (float) Math.max(0.0, Math.min(1.0, (mouseY - this.dragOffsetY) / maxY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingWidget && button == 0) {
            this.draggingWidget = false;
            MusicConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        MusicConfig.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    private static final class OpacitySlider extends AbstractSliderButton {
        OpacitySlider(int x, int y, int width, int height, float value) {
            super(x, y, width, height, Component.empty(), value);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            int pct = Math.round((float) this.value * 100.0f);
            setMessage(Component.translatable("musichud.opacity").copy().append(": " + pct + "%"));
        }

        @Override
        protected void applyValue() {
            MusicConfig.get().opacity = (float) this.value;
        }
    }

    private static final class ScaleSlider extends AbstractSliderButton {
        ScaleSlider(int x, int y, int width, int height, float scale) {
            super(x, y, width, height, Component.empty(), (scale - 0.5f) / 1.5f);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            float scale = 0.5f + (float) this.value * 1.5f;
            setMessage(Component.translatable("musichud.scale").copy().append(String.format(": %.1fx", scale)));
        }

        @Override
        protected void applyValue() {
            MusicConfig.get().scale = 0.5f + (float) this.value * 1.5f;
        }
    }
}
