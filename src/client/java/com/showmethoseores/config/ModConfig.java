package com.showmethoseores.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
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

    public static final boolean DEFAULT_ENABLED = false;
    public static final int DEFAULT_RENDER_DISTANCE_CHUNKS = 4;
    public static final int DEFAULT_MAX_VISIBLE_BLOCKS = 1536;
    public static final int DEFAULT_OPACITY_PERCENT = 85;
    public static final OutlineMode DEFAULT_OUTLINE_MODE = OutlineMode.ON;
    public static final OutlineColor DEFAULT_OUTLINE_COLOR = OutlineColor.GOLD;

    public record IntRange(int min, int max, int step) {
        public int normalize(double value) {
            double offset = Math.clamp(value, min, max) - min;
            return Math.clamp(min + Math.round(offset / step) * step, min, max);
        }
        public int value(double position) {
            return normalize(min + position * (max - min));
        }
        public double position(int value) { return (Math.clamp(value, min, max) - min) / (double) (max - min); }
    }
    public static final IntRange RENDER_DISTANCE = new IntRange(2, 16, 1);
    public static final IntRange VISIBLE_BLOCKS = new IntRange(256, 4096, 128);
    public static final IntRange OPACITY = new IntRange(20, 100, 5);

    private static final Logger LOGGER = LoggerFactory.getLogger("ShowMeThoseOres/Config");
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;
    private static Runnable rebuildIndex = TargetBlockIndex::rebuildLoaded;
    private static final Predicate<Identifier> REGISTERED_BLOCK = id -> BuiltInRegistries.BLOCK.containsKey(id);
    private static Predicate<Identifier> blockExists = REGISTERED_BLOCK;
    private static String saveBaseline;
    private static Set<String> indexedBlocks = Set.of();

    private static Path configPath() {
        if (configPath == null) {
            configPath = FabricLoader.getInstance().getConfigDir().resolve("showmethoseores.json");
        }
        return configPath;
    }

    static void configureForTests(Path path, Runnable rebuild, Predicate<Identifier> exists) {
        configPath = path;
        rebuildIndex = rebuild;
        blockExists = exists;
        saveBaseline = null;
        indexedBlocks = Set.of();
    }

    static void resetTestDependencies() {
        configPath = null;
        rebuildIndex = TargetBlockIndex::rebuildLoaded;
        blockExists = REGISTERED_BLOCK;
        saveBaseline = null;
        indexedBlocks = Set.of();
        restoreDefaults();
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
        boolean missing = Files.notExists(configPath());
        PersistedConfig loaded = null;
        if (!missing) {
            try {
                JsonObject input = GSON.fromJson(Files.readString(configPath(), StandardCharsets.UTF_8), JsonObject.class);
                if (input != null) {
                    input.remove("configVersion");
                    loaded = GSON.fromJson(input, PersistedConfig.class);
                }
                if (loaded == null) {
                    LOGGER.warn("Could not read {}; using defaults", configPath());
                }
            } catch (Exception exception) {
                LOGGER.warn("Could not read {}; using defaults", configPath(), exception);
            }
        }

        apply(loaded == null ? new PersistedConfig() : loaded);
        indexedBlocks = selectedBlocks;
        saveBaseline = missing ? null : serialize();
        if (missing) {
            save();
        }
    }

    private static String serialize() {
        PersistedConfig data = new PersistedConfig();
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
        // Other settings do not change which blocks are indexed.
        if (!indexedBlocks.equals(selectedBlocks)) {
            rebuildIndex.run();
            indexedBlocks = selectedBlocks;
        }
        String state = serialize();
        if (state.equals(saveBaseline)) return;

        try {
            Files.createDirectories(configPath().getParent());
            Path temporary = configPath().resolveSibling(configPath().getFileName() + ".tmp");
            Files.writeString(temporary, state, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, configPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary, configPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            saveBaseline = state;
        } catch (IOException exception) {
            LOGGER.error("Could not save {}", configPath(), exception);
        }
    }

    public static void resetDefaults() {
        restoreDefaults();
        save();
    }

    private static void restoreDefaults() {
        enabled = DEFAULT_ENABLED;
        renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
        maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
        opacityPercent = DEFAULT_OPACITY_PERCENT;
        outlineMode = DEFAULT_OUTLINE_MODE;
        outlineColor = DEFAULT_OUTLINE_COLOR;
        selectedBlocks = Set.of();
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

    private static void apply(PersistedConfig data) {
        enabled = data.enabled;
        renderDistanceChunks = RENDER_DISTANCE.normalize(data.renderDistanceChunks);
        maxVisibleBlocks = VISIBLE_BLOCKS.normalize(data.maxVisibleBlocks);
        opacityPercent = OPACITY.normalize(data.opacityPercent);
        outlineMode = data.outlineMode == null ? DEFAULT_OUTLINE_MODE : data.outlineMode;
        outlineColor = data.outlineColor == null ? DEFAULT_OUTLINE_COLOR : data.outlineColor;
        setSelectedBlocksInternal(data.selectedBlocks == null ? List.of() : data.selectedBlocks);
    }

    private static void setSelectedBlocksInternal(Collection<String> ids) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String raw : ids) {
            if (raw == null || raw.isBlank()) {
                continue;
            }

            String id = raw.trim().toLowerCase(Locale.ROOT);
            Identifier identifier = Identifier.tryParse(id);
            if (identifier != null && blockExists.test(identifier)) {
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
        renderDistanceChunks = RENDER_DISTANCE.normalize(value);
    }

    public static int getMaxVisibleBlocks() {
        return maxVisibleBlocks;
    }

    public static void setMaxVisibleBlocks(int value) {
        maxVisibleBlocks = VISIBLE_BLOCKS.normalize(value);
    }

    public static int getOpacityPercent() {
        return opacityPercent;
    }

    public static void setOpacityPercent(int value) {
        opacityPercent = OPACITY.normalize(value);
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

    private static final class PersistedConfig {
        int configVersion = 3;
        boolean enabled = DEFAULT_ENABLED;
        int renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
        int maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
        int opacityPercent = DEFAULT_OPACITY_PERCENT;
        OutlineMode outlineMode = DEFAULT_OUTLINE_MODE;
        OutlineColor outlineColor = DEFAULT_OUTLINE_COLOR;
        List<String> selectedBlocks = new ArrayList<>();
    }
}
