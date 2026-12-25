package com.leverfall.musichud;

import com.leverfall.musichud.core.MediaController;
import com.leverfall.musichud.core.MusicConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/**
 * MusicHUD Fabric client entrypoint (Minecraft 1.21.9 – 1.21.11).
 * Author: by leverfall_
 */
public class MusicHudClient implements ClientModInitializer {
    private boolean prevPlayPauseDown = false;
    private boolean prevTrackDown = false;
    private boolean prevNextDown = false;

    @Override
    public void onInitializeClient() {
        MusicConfig.load();
        MediaController.start();

        HudElementRegistry.addLast(
                ResourceLocation.fromNamespaceAndPath("musichud", "hud"),
                (guiGraphics, deltaTracker) -> MusicHudRenderer.renderHud(guiGraphics)
        );

        ClientTickEvents.END_CLIENT_TICK.register(this::handleHotkeys);
    }

    private void handleHotkeys(Minecraft client) {
        if (client.player == null || client.screen != null) {
            prevPlayPauseDown = false;
            prevTrackDown = false;
            prevNextDown = false;
            return;
        }
        long handle = client.getWindow().handle();
        MusicConfig cfg = MusicConfig.get();

        boolean pp = cfg.keyPlayPause > 0 && GLFW.glfwGetKey(handle, cfg.keyPlayPause) == GLFW.GLFW_PRESS;
        boolean pr = cfg.keyPrevious > 0 && GLFW.glfwGetKey(handle, cfg.keyPrevious) == GLFW.GLFW_PRESS;
        boolean nx = cfg.keyNext > 0 && GLFW.glfwGetKey(handle, cfg.keyNext) == GLFW.GLFW_PRESS;

        if (pp && !prevPlayPauseDown) MediaController.togglePlayPause();
        if (pr && !prevTrackDown) MediaController.previousTrack();
        if (nx && !prevNextDown) MediaController.nextTrack();

        prevPlayPauseDown = pp;
        prevTrackDown = pr;
        prevNextDown = nx;
    }
}
