package com.showmethoseores.config;

import org.junit.jupiter.api.BeforeEach;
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
                id -> id.equals("minecraft:diamond_ore") || id.equals("minecraft:gold_ore"));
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
        assertTrue(Files.readString(file).contains("\"opacityPercent\": 50"));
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

    @Test void oldConfigMigratesAndWritesVersionThree() throws Exception {
        Files.writeString(file, "{\"configVersion\":1,\"enabled\":true,\"renderDistanceChunks\":12,\"maxVisibleBlocks\":256}");
        ModConfig.load();
        assertFalse(ModConfig.isEnabled());
        assertEquals(4, ModConfig.getRenderDistanceChunks());
        assertEquals(1536, ModConfig.getMaxVisibleBlocks());
        assertTrue(Files.readString(file).contains("\"configVersion\": 3"));
    }
}
