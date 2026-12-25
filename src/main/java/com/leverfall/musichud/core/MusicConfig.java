package com.leverfall.musichud.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persistent JSON configuration for MusicHUD.
 * Author: by leverfall_
 */
public class MusicConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = Path.of("config", "musichud.json");

    public boolean enabled = true;
    public boolean showArtist = true;
    public boolean hideWhenStopped = false;

    // Normalized HUD anchor position (0.0 .. 1.0 of available screen space)
    public float posX = 0.02f;
    public float posY = 0.04f;

    public float opacity = 0.72f;
    public float scale = 1.0f;

    // Configurable GLFW key codes (editable right inside Mod Menu!)
    public int keyPlayPause = GLFW.GLFW_KEY_F8;
    public int keyPrevious = GLFW.GLFW_KEY_F7;
    public int keyNext = GLFW.GLFW_KEY_F9;

    private static MusicConfig instance = new MusicConfig();

    public static MusicConfig get() {
        return instance;
    }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            instance = new MusicConfig();
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
            MusicConfig loaded = GSON.fromJson(reader, MusicConfig.class);
            if (loaded != null) {
                loaded.sanitize();
                instance = loaded;
            }
        } catch (IOException | RuntimeException e) {
            instance = new MusicConfig();
        }
    }

    public static void save() {
        instance.sanitize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException ignored) {
        }
    }

    public void resetPosition() {
        this.posX = 0.02f;
        this.posY = 0.04f;
    }

    public void sanitize() {
        if (Float.isNaN(posX)) posX = 0.02f;
        if (Float.isNaN(posY)) posY = 0.04f;
        if (Float.isNaN(opacity)) opacity = 0.72f;
        if (Float.isNaN(scale)) scale = 1.0f;

        posX = Math.max(0.0f, Math.min(1.0f, posX));
        posY = Math.max(0.0f, Math.min(1.0f, posY));
        opacity = Math.max(0.0f, Math.min(1.0f, opacity));
        scale = Math.max(0.5f, Math.min(2.0f, scale));
    }
}
