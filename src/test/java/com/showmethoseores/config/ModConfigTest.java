package com.showmethoseores.config;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ModConfigTest {
    @TempDir Path directory;
    private Path file;
    private AtomicInteger rebuilds;

    @BeforeEach void setUp() {
        file = directory.resolve("showmethoseores.json");
        rebuilds = new AtomicInteger();
        ModConfig.configureForTests(file, rebuilds::incrementAndGet,
                id -> id.toString().equals("minecraft:diamond_ore") || id.toString().equals("minecraft:gold_ore"));
    }

    @AfterEach void tearDown() {
        ModConfig.resetTestDependencies();
    }

    @Test void sliderValuesClampSnapAndRoundTrip() {
        for (ModConfig.IntRange range : List.of(ModConfig.RENDER_DISTANCE, ModConfig.VISIBLE_BLOCKS, ModConfig.OPACITY)) {
            assertEquals(range.min(), range.value(-1));
            assertEquals(range.max(), range.value(2));
            for (int value = range.min(); value <= range.max(); value += range.step()) {
                assertEquals(value, range.value(range.position(value)));
            }
        }
        assertEquals(256, ModConfig.VISIBLE_BLOCKS.value(63.6 / 3840));
        assertEquals(384, ModConfig.VISIBLE_BLOCKS.value(64.0 / 3840));
    }

    @Test void unchangedSettingsDoNotWriteOrRebuild() throws Exception {
        ModConfig.load();
        Files.writeString(file, Files.readString(file) + "\n ");
        String before = Files.readString(file);
        ModConfig.save();
        assertEquals(before, Files.readString(file));
        assertEquals(0, rebuilds.get());
        ModConfig.setOpacityPercent(50);
        ModConfig.save();
        assertEquals(50, JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("opacityPercent").getAsInt());
        assertEquals(0, rebuilds.get());
    }

    @Test void selectedBlocksAreCanonicalAndOnlyChangesRebuild() {
        ModConfig.load();
        ModConfig.setSelectedBlocks(List.of(" Diamond_Ore ", "minecraft:diamond_ore", "missing", "!"));
        ModConfig.save();
        assertEquals(java.util.Set.of("minecraft:diamond_ore"), ModConfig.getSelectedBlocks());
        assertEquals(1, rebuilds.get());
        ModConfig.setSelectedBlocks(List.of("minecraft:diamond_ore"));
        ModConfig.save();
        assertEquals(1, rebuilds.get());
    }

    @Test void oldConfigKeepsValuesAndDoesNotRewrite() throws Exception {
        String original = "{\"configVersion\":1,\"enabled\":true,\"renderDistanceChunks\":12,\"maxVisibleBlocks\":256}";
        Files.writeString(file, original);
        ModConfig.load();
        assertTrue(ModConfig.isEnabled());
        assertEquals(12, ModConfig.getRenderDistanceChunks());
        assertEquals(256, ModConfig.getMaxVisibleBlocks());
        ModConfig.save();
        assertEquals(original, Files.readString(file));
    }

    @Test void versionMarkerDoesNotAffectLoadedSettings() throws Exception {
        String original = "{\"configVersion\":\"legacy\",\"enabled\":true}";
        Files.writeString(file, original);
        ModConfig.load();
        assertTrue(ModConfig.isEnabled());
        ModConfig.save();
        assertEquals(original, Files.readString(file));
    }

    @Test void missingFileCreatesDefaultsWithVersionThree() throws Exception {
        ModConfig.load();
        assertEquals(3, JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("configVersion").getAsInt());
        assertFalse(ModConfig.isEnabled());
    }

    @Test void partialVersionlessConfigKeepsValuesAndNormalizesBoundsWithoutRewriting() throws Exception {
        String original = "{\"enabled\":true,\"renderDistanceChunks\":99,\"maxVisibleBlocks\":330,\"opacityPercent\":1,\"selectedBlocks\":[\" Diamond_Ore \",\"missing\"]}";
        Files.writeString(file, original);
        ModConfig.load();
        assertTrue(ModConfig.isEnabled());
        assertEquals(16, ModConfig.getRenderDistanceChunks());
        assertEquals(384, ModConfig.getMaxVisibleBlocks());
        assertEquals(20, ModConfig.getOpacityPercent());
        assertEquals(ModConfig.DEFAULT_OUTLINE_MODE, ModConfig.getOutlineMode());
        assertEquals(java.util.Set.of("minecraft:diamond_ore"), ModConfig.getSelectedBlocks());
        ModConfig.save();
        assertEquals(original, Files.readString(file));
    }

    @Test void unreadableContentsStayUntouchedUntilSettingsChange() throws Exception {
        for (String original : List.of("{invalid", "{enabled:true}", "", "null")) {
            Files.writeString(file, original);
            ModConfig.load();
            assertFalse(ModConfig.isEnabled());
            assertEquals(ModConfig.DEFAULT_OPACITY_PERCENT, ModConfig.getOpacityPercent());
            ModConfig.save();
            assertEquals(original, Files.readString(file));
            ModConfig.setOpacityPercent(50);
            ModConfig.save();
            var saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            assertEquals(50, saved.get("opacityPercent").getAsInt());
            assertEquals(3, saved.get("configVersion").getAsInt());
        }
    }

    @Test void readFailureLeavesExistingPathUntouched() throws Exception {
        Files.createDirectory(file);
        ModConfig.load();
        assertFalse(ModConfig.isEnabled());
        ModConfig.save();
        assertTrue(Files.isDirectory(file));
    }
}
