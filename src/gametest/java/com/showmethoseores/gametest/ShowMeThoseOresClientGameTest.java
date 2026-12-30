package com.showmethoseores.gametest;

import com.showmethoseores.render.TargetBlockIndex;
import com.showmethoseores.render.TargetBlockRenderer;
import net.minecraft.world.phys.Vec3;
import com.showmethoseores.ui.BlockSelectionScreen;
import com.showmethoseores.ui.ConfigScreen;
import com.showmethoseores.config.ModConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class ShowMeThoseOresClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        testScreens(context);
        testWorldOverlay(context);
        ModConfig.resetDefaults();
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
    }

    private static void testScreens(ClientGameTestContext context) {

        context.setScreen(() -> new net.minecraft.client.gui.screens.options.VideoSettingsScreen(
                null, Minecraft.getInstance(), Minecraft.getInstance().options));
        context.waitTicks(2);
        context.takeScreenshot("showmethoseores-vanilla-video-settings");

        context.setScreen(() -> new ConfigScreen(null));
        context.waitTicks(2);
        context.takeScreenshot("showmethoseores-fallback-config");

        context.setScreen(ShowMeThoseOresClientGameTest::openSodiumVideoSettings);
        context.waitTicks(2);
        context.takeScreenshot("showmethoseores-sodium-video-settings");

        ModConfig.setSelectedBlocks(List.of(
                "minecraft:diamond_ore",
                "minecraft:deepslate_diamond_ore",
                "minecraft:iron_ore"
        ));
        ModConfig.save();
        context.setScreen(() -> new BlockSelectionScreen(null));
        context.waitTicks(2);
        context.takeScreenshot("showmethoseores-block-picker");

        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
    }

    private static net.minecraft.client.gui.screens.Screen openSodiumVideoSettings() {
        try {
            Class<?> screenClass = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
            return (net.minecraft.client.gui.screens.Screen) screenClass
                    .getMethod("createScreen", net.minecraft.client.gui.screens.Screen.class)
                    .invoke(null, (Object) null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not open Sodium Video Settings", exception);
        }
    }
    private static void testWorldOverlay(ClientGameTestContext context) {
        ModConfig.setEnabled(false);
        ModConfig.setSelectedBlocks(Set.of("minecraft:diamond_ore"));
        ModConfig.setRenderDistanceChunks(8);
        ModConfig.setMaxVisibleBlocks(256);
        ModConfig.setOpacityPercent(100);
        ModConfig.save();

        try (TestSingleplayerContext singleplayer = context.worldBuilder()
                .setUseConsistentSettings(true)
                .create()) {
            TestServerConnection connection = singleplayer.getConnection();
            connection.waitForChunksRender();

            BlockPos base = singleplayer.getServer().computeOnServer(server -> {
                BlockPos playerBase = connection.getServerPlayer().blockPosition();
                buildTestArena(connection.getServerLevel(), playerBase);
                return playerBase;
            });
            BlockPos targetCenter = base.offset(0, 1, 5);

            context.waitTick();
            connection.waitForClientboundPackets();
            connection.waitForChunksRender(false);
            context.waitTicks(5);
            context.getInput().lookAt(targetCenter);
            context.waitTicks(3);

            int indexed = context.computeOnClient(client -> {
                TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
                TargetBlockIndex.selectNear(Vec3.atCenterOf(client.player.blockPosition()), 8, null, 256, selection,
                        geometryFilter(client));
                return selection.size();
            });
            if (indexed < 9) {
                throw new AssertionError("Expected at least 9 indexed ore blocks, got " + indexed);
            }

            Path hidden = context.takeScreenshot("showmethoseores-overlay-disabled");
            ModConfig.setEnabled(true);
            ModConfig.save();
            context.waitTicks(3);
            Path revealed = context.takeScreenshot("showmethoseores-overlay-enabled");

            int changedPixels = countCentralDifference(hidden, revealed);
            if (changedPixels < 100) {
                throw new AssertionError("Overlay did not visibly render; changed pixels: " + changedPixels);
            }

            testEmptyModelDoesNotConsumeBudget(context, singleplayer, base);
            stressTestDenseField(context, singleplayer, base);
        }
    }

    private static Predicate<BlockPos> geometryFilter(Minecraft client) {
        return TargetBlockRenderer.geometryFilter(client.level,
                client.getModelManager().getBlockStateModelSet(), client.getBlockColors());
    }

    private static void testEmptyModelDoesNotConsumeBudget(ClientGameTestContext context,
                                                           TestSingleplayerContext singleplayer,
                                                           BlockPos base) {
        BlockState emptyModel = Blocks.CHEST.defaultBlockState();
        BlockPos emptyPos = base.offset(0, 3, 0);
        ModConfig.setSelectedBlocks(Set.of("minecraft:chest", "minecraft:diamond_ore"));
        ModConfig.save();
        TestServerConnection connection = singleplayer.getConnection();
        singleplayer.getServer().computeOnServer(server -> {
            connection.getServerLevel().setBlock(emptyPos, emptyModel, 3, 512);
            return null;
        });
        context.waitTick();
        connection.waitForClientboundPackets();
        context.waitTicks(3);

        context.computeOnClient(client -> {
            var filter = geometryFilter(client);
            BlockState actual = client.level.getBlockState(emptyPos);
            if (!actual.is(Blocks.CHEST) || actual.getRenderShape() != RenderShape.MODEL || filter.test(emptyPos)) {
                throw new AssertionError("Expected a chest with no baked geometry at " + emptyPos);
            }
            boolean[] sawEmpty = {false};
            TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
            TargetBlockIndex.selectNear(Vec3.atCenterOf(emptyPos), 8, null, 1, selection, pos -> {
                if (pos.equals(emptyPos)) sawEmpty[0] = true;
                return filter.test(pos);
            });
            if (!sawEmpty[0] || selection.size() != 1
                    || !client.level.getBlockState(selection.position(0)).is(Blocks.DIAMOND_ORE)) {
                throw new AssertionError("Empty model consumed the budget or a visible ore was not selected");
            }
            return null;
        });
        ModConfig.setSelectedBlocks(Set.of("minecraft:diamond_ore"));
        ModConfig.save();
    }

    private static void stressTestDenseField(ClientGameTestContext context,
                                             TestSingleplayerContext singleplayer,
                                             BlockPos base) {
        TestServerConnection connection = singleplayer.getConnection();
        singleplayer.getServer().computeOnServer(server -> {
            ServerLevel level = connection.getServerLevel();
            BlockState ore = Blocks.DIAMOND_ORE.defaultBlockState();
            for (int x = -16; x <= 16; x++) {
                for (int y = -1; y <= 10; y++) {
                    for (int z = 14; z <= 18; z++) {
                        level.setBlock(base.offset(x, y, z), ore, 3, 512);
                    }
                }
            }
            return null;
        });
        context.waitTick();
        connection.waitForClientboundPackets();
        context.waitTicks(5);

        ModConfig.setRenderDistanceChunks(4);
        ModConfig.setMaxVisibleBlocks(ModConfig.DEFAULT_MAX_VISIBLE_BLOCKS);
        ModConfig.setEnabled(false);
        ModConfig.save();

        int selected = context.computeOnClient(client -> {
            TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
            TargetBlockIndex.selectNear(client.player.position(), 4, null,
                    ModConfig.DEFAULT_MAX_VISIBLE_BLOCKS, selection,
                    geometryFilter(client));
            return selection.size();
        });
        if (selected != ModConfig.DEFAULT_MAX_VISIBLE_BLOCKS) {
            throw new AssertionError("Expected the dense field to fill the render budget, got " + selected);
        }

        context.waitTicks(3);
        Path stressHidden = context.takeScreenshot("showmethoseores-stress-disabled");
        ModConfig.setEnabled(true);
        context.waitTicks(30);
        int fps = context.computeOnClient(Minecraft::getFps);
        System.out.println("ShowMeThoseOres dense stress FPS: " + fps
                + " with " + selected + " selected target blocks");
        Path stressRevealed = context.takeScreenshot("showmethoseores-stress-enabled");

        int changedPixels = countCentralDifference(stressHidden, stressRevealed);
        if (changedPixels < 500) {
            throw new AssertionError("Dense overlay did not render; changed pixels: " + changedPixels);
        }
    }

    private static void buildTestArena(ServerLevel level, BlockPos base) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState diamondOre = Blocks.DIAMOND_ORE.defaultBlockState();

        for (int x = -4; x <= 4; x++) {
            for (int y = -2; y <= 6; y++) {
                for (int z = -1; z <= 9; z++) {
                    level.setBlock(base.offset(x, y, z), air, 3, 512);
                }
            }
        }

        for (int x = -3; x <= 3; x++) {
            for (int y = -1; y <= 5; y++) {
                level.setBlock(base.offset(x, y, 2), stone, 3, 512);
            }
        }

        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                level.setBlock(base.offset(x, y, 5), diamondOre, 3, 512);
            }
        }

        level.setBlock(base.offset(0, -2, 5), Blocks.STONE.defaultBlockState(), 3, 512);
    }

    private static int countCentralDifference(Path first, Path second) {
        try {
            BufferedImage a = ImageIO.read(first.toFile());
            BufferedImage b = ImageIO.read(second.toFile());
            if (a == null || b == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
                throw new AssertionError("Screenshot dimensions did not match");
            }

            int minX = a.getWidth() / 4;
            int maxX = a.getWidth() * 3 / 4;
            int minY = a.getHeight() / 5;
            int maxY = a.getHeight() * 4 / 5;
            int changed = 0;
            for (int y = minY; y < maxY; y++) {
                for (int x = minX; x < maxX; x++) {
                    int colorA = a.getRGB(x, y);
                    int colorB = b.getRGB(x, y);
                    int dr = Math.abs((colorA >> 16 & 0xFF) - (colorB >> 16 & 0xFF));
                    int dg = Math.abs((colorA >> 8 & 0xFF) - (colorB >> 8 & 0xFF));
                    int db = Math.abs((colorA & 0xFF) - (colorB & 0xFF));
                    if (dr + dg + db > 36) {
                        changed++;
                    }
                }
            }
            return changed;
        } catch (IOException exception) {
            throw new AssertionError("Could not read gametest screenshots", exception);
        }
    }
}
