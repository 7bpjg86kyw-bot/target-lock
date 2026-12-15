package com.targetlock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Saved to config/targetlock.json. Key bindings are saved by Minecraft in options.txt. */
public class TargetConfig {
    public boolean enabled = true;
    public boolean showName = true;
    public boolean indicator = true;
    public boolean arrow = true;
    public boolean smooth = true;
    public boolean throughWalls = true;
    public int color = 0x2F7BFF;
    public int thickness = 2;
    public int section = 0;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static TargetConfig instance = new TargetConfig();

    public static TargetConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("targetlock.json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                TargetConfig read = GSON.fromJson(Files.readString(file()), TargetConfig.class);
                if (read != null) instance = read;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[TARGET LOCK] Broken config, using defaults: " + e.getMessage());
        }
        instance.color &= 0xFFFFFF;
        instance.thickness = Math.max(0, Math.min(6, instance.thickness));
        instance.section = Math.max(0, Math.min(3, instance.section));
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            System.err.println("[TARGET LOCK] Could not save config: " + e.getMessage());
        }
    }

    public static void resetToDefaults() {
        instance = new TargetConfig();
        save();
    }
}
