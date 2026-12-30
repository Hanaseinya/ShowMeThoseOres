package com.showmethoseores.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.showmethoseores.render.TargetBlockIndex;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;


public final class ModConfig {
    public static final int CONFIG_VERSION = 3;

    public static final boolean DEFAULT_ENABLED = false;
    public static final int DEFAULT_RENDER_DISTANCE_CHUNKS = 4;
    public static final int DEFAULT_MAX_VISIBLE_BLOCKS = 1536;
    public static final int DEFAULT_OPACITY_PERCENT = 85;
    public static final OutlineMode DEFAULT_OUTLINE_MODE = OutlineMode.ON;
    public static final OutlineColor DEFAULT_OUTLINE_COLOR = OutlineColor.GOLD;

    public static final int MIN_RENDER_DISTANCE_CHUNKS = 2;
    public static final int MAX_RENDER_DISTANCE_CHUNKS = 16;
    public static final int MIN_VISIBLE_BLOCKS = 256;
    public static final int MAX_VISIBLE_BLOCKS = 4096;
    public static final int VISIBLE_BLOCKS_STEP = 128;
    public static final int MIN_OPACITY_PERCENT = 20;
    public static final int MAX_OPACITY_PERCENT = 100;
    public static final int OPACITY_STEP = 5;

    private static final Logger LOGGER = LoggerFactory.getLogger("ShowMeThoseOres/Config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;
    private static Runnable rebuildIndex = TargetBlockIndex::rebuildLoaded;
    private static Predicate<String> blockExists = id -> BuiltInRegistries.BLOCK.containsKey(Identifier.tryParse(id));
    private static String savedState;
    private static Set<String> indexedBlocks = Set.of();

    private static Path configPath() {
        if (configPath == null) {
            configPath = FabricLoader.getInstance().getConfigDir().resolve("showmethoseores.json");
        }
        return configPath;
    }

    static void configureForTests(Path path, Runnable rebuild, Predicate<String> exists) {
        configPath = path;
        rebuildIndex = rebuild;
        blockExists = exists;
        savedState = null;
        indexedBlocks = Set.of();
    }

    private static volatile boolean enabled = DEFAULT_ENABLED;
    private static volatile int renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
    private static volatile int maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
    private static volatile int opacityPercent = DEFAULT_OPACITY_PERCENT;
    private static volatile OutlineMode outlineMode = DEFAULT_OUTLINE_MODE;
    private static volatile OutlineColor outlineColor = DEFAULT_OUTLINE_COLOR;
    private static volatile Set<String> selectedBlocks = Set.of();

    private ModConfig() {
    }

    public static synchronized void load() {
        boolean needsSave = !Files.exists(configPath());
        Data loaded = null;

        if (!needsSave) {
            try {
                loaded = GSON.fromJson(Files.readString(configPath(), StandardCharsets.UTF_8), Data.class);
            } catch (Exception exception) {
                LOGGER.warn("Could not read {}; restoring defaults", configPath(), exception);
                needsSave = true;
            }
        }

        if (loaded == null) needsSave = true;
        Data data = loaded == null ? new Data() : loaded;
        apply(data);

        if (loaded != null && loaded.configVersion < CONFIG_VERSION) {
            if (loaded.configVersion < 2) {

                renderDistanceChunks = Math.min(renderDistanceChunks, DEFAULT_RENDER_DISTANCE_CHUNKS);
                maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
                enabled = false;
            }

            needsSave = true;
        }

        indexedBlocks = selectedBlocks;
        savedState = needsSave ? null : serialize();
        if (needsSave) {
            save();
        }
    }

    private static String serialize() {
        Data data = new Data();
        data.configVersion = CONFIG_VERSION;
        data.enabled = enabled;
        data.renderDistanceChunks = renderDistanceChunks;
        data.maxVisibleBlocks = maxVisibleBlocks;
        data.opacityPercent = opacityPercent;
        data.outlineMode = outlineMode;
        data.outlineColor = outlineColor;
        data.selectedBlocks = new ArrayList<>(selectedBlocks);
        return GSON.toJson(data);
    }

    public static synchronized void save() {
        if (!indexedBlocks.equals(selectedBlocks)) {
            rebuildIndex.run();
            indexedBlocks = selectedBlocks;
        }
        String state = serialize();
        if (state.equals(savedState)) return;

        try {
            Files.createDirectories(configPath().getParent());
            Path temporary = configPath().resolveSibling(configPath().getFileName() + ".tmp");
            Files.writeString(temporary, state, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, configPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary, configPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            savedState = state;
        } catch (IOException exception) {
            LOGGER.error("Could not save {}", configPath(), exception);
        }
    }

    public static void resetDefaults() {
        enabled = DEFAULT_ENABLED;
        renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
        maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
        opacityPercent = DEFAULT_OPACITY_PERCENT;
        outlineMode = DEFAULT_OUTLINE_MODE;
        outlineColor = DEFAULT_OUTLINE_COLOR;
        selectedBlocks = Set.of();
        save();
    }

    public static boolean matches(BlockState state) {
        if (state.isAir()) {
            return false;
        }


        Set<String> selected = selectedBlocks;
        if (selected.isEmpty()) {
            return false;
        }

        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return selected.contains(id.toString());
    }

    private static void apply(Data data) {
        enabled = data.enabled;
        renderDistanceChunks = clamp(data.renderDistanceChunks, MIN_RENDER_DISTANCE_CHUNKS, MAX_RENDER_DISTANCE_CHUNKS);
        maxVisibleBlocks = snap(data.maxVisibleBlocks, MIN_VISIBLE_BLOCKS, MAX_VISIBLE_BLOCKS, VISIBLE_BLOCKS_STEP);
        opacityPercent = snap(data.opacityPercent, MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT, OPACITY_STEP);
        outlineMode = data.outlineMode == null ? DEFAULT_OUTLINE_MODE : data.outlineMode;
        outlineColor = data.outlineColor == null ? DEFAULT_OUTLINE_COLOR : data.outlineColor;
        setSelectedBlocksInternal(data.selectedBlocks == null ? List.of() : data.selectedBlocks);
    }

    public static int rangeValue(double position, int min, int max, int step) {
        return snap((int) Math.round(min + Math.max(0.0, Math.min(1.0, position)) * (max - min)), min, max, step);
    }

    public static double rangePosition(int value, int min, int max) {
        return (clamp(value, min, max) - min) / (double) (max - min);
    }

    private static int snap(int value, int min, int max, int step) {
        int clamped = clamp(value, min, max);
        return clamp(min + Math.round((clamped - min) / (float) step) * step, min, max);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void setSelectedBlocksInternal(Collection<String> ids) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String raw : ids) {
            if (raw == null || raw.isBlank()) {
                continue;
            }

            String id = raw.trim().toLowerCase(Locale.ROOT);
            Identifier identifier = Identifier.tryParse(id);
            if (identifier != null && blockExists.test(identifier.toString())) {
                normalized.add(identifier.toString());
            }
        }
        if (!selectedBlocks.equals(normalized)) {
            selectedBlocks = Collections.unmodifiableSet(normalized);
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static int getRenderDistanceChunks() {
        return renderDistanceChunks;
    }

    public static void setRenderDistanceChunks(int value) {
        renderDistanceChunks = clamp(value, MIN_RENDER_DISTANCE_CHUNKS, MAX_RENDER_DISTANCE_CHUNKS);
    }

    public static int getMaxVisibleBlocks() {
        return maxVisibleBlocks;
    }

    public static void setMaxVisibleBlocks(int value) {
        maxVisibleBlocks = snap(value, MIN_VISIBLE_BLOCKS, MAX_VISIBLE_BLOCKS, VISIBLE_BLOCKS_STEP);
    }

    public static int getOpacityPercent() {
        return opacityPercent;
    }

    public static void setOpacityPercent(int value) {
        opacityPercent = snap(value, MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT, OPACITY_STEP);
    }


    public static OutlineMode getOutlineMode() {
        return outlineMode;
    }

    public static void setOutlineMode(OutlineMode value) {
        outlineMode = value == null ? DEFAULT_OUTLINE_MODE : value;
    }

    public static OutlineColor getOutlineColor() {
        return outlineColor;
    }

    public static void setOutlineColor(OutlineColor value) {
        outlineColor = value == null ? DEFAULT_OUTLINE_COLOR : value;
    }

    public static Set<String> getSelectedBlocks() {
        return selectedBlocks;
    }

    public static void setSelectedBlocks(Collection<String> ids) {
        setSelectedBlocksInternal(ids);
    }

    public static void toggleSelectedBlock(String id) {
        LinkedHashSet<String> updated = new LinkedHashSet<>(selectedBlocks);
        Identifier parsed = id == null ? null : Identifier.tryParse(id.trim().toLowerCase(Locale.ROOT));
        if (parsed == null) return;
        String normalized = parsed.toString();
        if (!updated.remove(normalized)) {
            updated.add(normalized);
        }
        setSelectedBlocksInternal(updated);
    }

    private static final class Data {
        int configVersion = 0;
        boolean enabled = DEFAULT_ENABLED;
        int renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
        int maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
        int opacityPercent = DEFAULT_OPACITY_PERCENT;
        OutlineMode outlineMode = DEFAULT_OUTLINE_MODE;
        OutlineColor outlineColor = DEFAULT_OUTLINE_COLOR;
        List<String> selectedBlocks = new ArrayList<>();
    }
}
