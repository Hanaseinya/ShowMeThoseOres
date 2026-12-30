package com.showmethoseores.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.showmethoseores.client.render.TargetBlockIndex;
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


public final class ShowMeThoseOresConfig {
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
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("showmethoseores.json");

    private static volatile boolean enabled = DEFAULT_ENABLED;
    private static volatile int renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
    private static volatile int maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
    private static volatile int opacityPercent = DEFAULT_OPACITY_PERCENT;
    private static volatile OutlineMode outlineMode = DEFAULT_OUTLINE_MODE;
    private static volatile OutlineColor outlineColor = DEFAULT_OUTLINE_COLOR;
    private static volatile Set<String> selectedBlocks = Set.of();

    private ShowMeThoseOresConfig() {
    }

    public static synchronized void load() {
        boolean needsSave = !Files.exists(CONFIG_PATH);
        Data loaded = null;

        if (!needsSave) {
            try {
                loaded = GSON.fromJson(Files.readString(CONFIG_PATH, StandardCharsets.UTF_8), Data.class);
            } catch (Exception exception) {
                LOGGER.warn("Could not read {}; restoring defaults", CONFIG_PATH, exception);
                needsSave = true;
            }
        }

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

        if (needsSave) {
            save();
        }
    }

    public static synchronized void save() {
        Data data = new Data();
        data.configVersion = CONFIG_VERSION;
        data.enabled = enabled;
        data.renderDistanceChunks = renderDistanceChunks;
        data.maxVisibleBlocks = maxVisibleBlocks;
        data.opacityPercent = opacityPercent;
        data.outlineMode = outlineMode;
        data.outlineColor = outlineColor;
        data.selectedBlocks = new ArrayList<>(selectedBlocks);

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Path temporary = CONFIG_PATH.resolveSibling(CONFIG_PATH.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(data), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.error("Could not save {}", CONFIG_PATH, exception);
        }
    }

    public static void saveAndRebuild() {
        save();
        TargetBlockIndex.rebuildLoaded();
    }

    public static void resetDefaults() {
        enabled = DEFAULT_ENABLED;
        renderDistanceChunks = DEFAULT_RENDER_DISTANCE_CHUNKS;
        maxVisibleBlocks = DEFAULT_MAX_VISIBLE_BLOCKS;
        opacityPercent = DEFAULT_OPACITY_PERCENT;
        outlineMode = DEFAULT_OUTLINE_MODE;
        outlineColor = DEFAULT_OUTLINE_COLOR;
        selectedBlocks = Set.of();
        saveAndRebuild();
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
        maxVisibleBlocks = snapVisibleBlocks(data.maxVisibleBlocks);
        opacityPercent = snapOpacity(data.opacityPercent);
        outlineMode = data.outlineMode == null ? DEFAULT_OUTLINE_MODE : data.outlineMode;
        outlineColor = data.outlineColor == null ? DEFAULT_OUTLINE_COLOR : data.outlineColor;
        setSelectedBlocksInternal(data.selectedBlocks == null ? List.of() : data.selectedBlocks);
    }

    private static int snapOpacity(int value) {
        int clamped = clamp(value, MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT);
        int steps = Math.round((clamped - MIN_OPACITY_PERCENT) / (float) OPACITY_STEP);
        return clamp(MIN_OPACITY_PERCENT + steps * OPACITY_STEP, MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT);
    }

    private static int snapVisibleBlocks(int value) {
        int clamped = clamp(value, MIN_VISIBLE_BLOCKS, MAX_VISIBLE_BLOCKS);
        int steps = Math.round((clamped - MIN_VISIBLE_BLOCKS) / (float) VISIBLE_BLOCKS_STEP);
        return clamp(MIN_VISIBLE_BLOCKS + steps * VISIBLE_BLOCKS_STEP, MIN_VISIBLE_BLOCKS, MAX_VISIBLE_BLOCKS);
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
            if (identifier != null && BuiltInRegistries.BLOCK.containsKey(identifier)) {
                normalized.add(id);
            }
        }
        selectedBlocks = Collections.unmodifiableSet(normalized);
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
        maxVisibleBlocks = snapVisibleBlocks(value);
    }

    public static int getOpacityPercent() {
        return opacityPercent;
    }

    public static void setOpacityPercent(int value) {
        opacityPercent = snapOpacity(value);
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
        String normalized = id.toLowerCase(Locale.ROOT);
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
