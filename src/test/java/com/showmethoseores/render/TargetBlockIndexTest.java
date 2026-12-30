package com.showmethoseores.render;

import com.showmethoseores.config.ModConfig;
import com.showmethoseores.render.TargetBlockIndex.TargetChange;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TargetBlockIndexTest {
    @Test void selectedNonModelBlocksAreNotTargets() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var previous = ModConfig.getSelectedBlocks();
        try {
            ModConfig.setSelectedBlocks(List.of("minecraft:barrier", "minecraft:diamond_ore"));
            assertTrue(ModConfig.getSelectedBlocks().contains("minecraft:barrier"));
            assertFalse(TargetBlockIndex.isTarget(Blocks.BARRIER.defaultBlockState()));
            assertTrue(TargetBlockIndex.isTarget(Blocks.DIAMOND_ORE.defaultBlockState()));
            assertFalse(TargetBlockIndex.isTarget(Blocks.STONE.defaultBlockState()));
        } finally {
            ModConfig.setSelectedBlocks(previous);
        }
    }

    @Test void membershipChangesIgnoreNoOpAndCompareTargets() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var previous = ModConfig.getSelectedBlocks();
        try {
            ModConfig.setSelectedBlocks(List.of("minecraft:diamond_ore"));
            var stone = Blocks.STONE.defaultBlockState();
            var target = Blocks.DIAMOND_ORE.defaultBlockState();
            assertEquals(TargetChange.NONE, TargetBlockIndex.targetChange(null, target));
            assertEquals(TargetChange.NONE, TargetBlockIndex.targetChange(stone, stone));
            assertEquals(TargetChange.ADD, TargetBlockIndex.targetChange(stone, target));
            assertEquals(TargetChange.REMOVE, TargetBlockIndex.targetChange(target, stone));
            assertEquals(TargetChange.NONE, TargetBlockIndex.targetChange(target, target));
        } finally {
            ModConfig.setSelectedBlocks(previous);
        }
    }

    @Test void geometryFilterDoesNotConsumeBudgetAndSkipsDistantCandidates() {
        TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
        selection.prepare(1);
        var empty = new BlockPos(0, 0, 0);
        var visible = new BlockPos(1, 0, 0);
        selection.offer(empty, 0, pos -> false);
        selection.offer(visible, 1, pos -> true);
        selection.offer(new BlockPos(2, 0, 0), 2, pos -> { fail("distant candidate checked"); return true; });
        assertEquals(1, selection.size());
        assertEquals(visible, selection.position(0));
    }

    @Test void reusedSelectionRespectsLowerLimitAndKeepsNearestTargets() {
        TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
        selection.prepare(4096);
        for (int x = 0; x < 500; x++) {
            selection.offer(new BlockPos(x, 0, 0), x, pos -> true);
        }
        selection.sortAscending();

        selection.prepare(256);
        for (int x = 499; x >= 0; x--) {
            selection.offer(new BlockPos(x, 0, 0), x, pos -> true);
        }
        selection.sortAscending();

        assertEquals(256, selection.size());
        assertEquals(new BlockPos(0, 0, 0), selection.position(0));
        assertEquals(new BlockPos(255, 0, 0), selection.position(255));
    }
}
