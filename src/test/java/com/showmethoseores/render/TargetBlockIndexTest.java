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
        selection.offer(empty, 0, 0, pos -> false);
        selection.offer(visible, 1, 1, pos -> true);
        selection.offer(new BlockPos(2, 0, 0), 2, 2, pos -> { fail("distant candidate checked"); return true; });
        assertEquals(1, selection.size());
        assertEquals(visible, selection.position(0));
    }

    @Test void xyzDeviationOutranksDistanceAndUsesDistanceAsTieBreaker() {
        TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
        selection.prepare(4);
        BlockPos lowDeviationDistant = new BlockPos(100, 0, 0);
        BlockPos deviationTwo = new BlockPos(0, 2, 0);
        BlockPos deviationOne = new BlockPos(0, 1, 0);
        BlockPos lowDeviationNear = new BlockPos(0, 0, 1);
        selection.offer(lowDeviationDistant, 0, 10000, pos -> true);
        selection.offer(deviationTwo, 2, 4, pos -> true);
        selection.offer(deviationOne, 1, 4, pos -> true);
        selection.offer(lowDeviationNear, 0, 1, pos -> true);
        selection.sortAscending();

        assertEquals(lowDeviationNear, selection.position(0));
        assertEquals(lowDeviationDistant, selection.position(1));
        assertEquals(deviationOne, selection.position(2));
        assertEquals(deviationTwo, selection.position(3));
    }

    @Test void budgetRetainsSmallestXyzDeviationsThenNearest() {
        TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
        selection.prepare(2);
        BlockPos deviationFive = new BlockPos(0, 5, 0);
        BlockPos lowDeviationFar = new BlockPos(100, 0, 0);
        BlockPos lowDeviationNear = new BlockPos(0, 0, 1);
        BlockPos deviationOne = new BlockPos(0, 1, 0);
        selection.offer(deviationFive, 5, 1, pos -> true);
        selection.offer(lowDeviationFar, 0, 10000, pos -> true);
        selection.offer(lowDeviationNear, 0, 1, pos -> true);
        selection.offer(deviationOne, 1, 1, pos -> true);
        selection.sortAscending();

        assertEquals(2, selection.size());
        assertEquals(lowDeviationNear, selection.position(0));
        assertEquals(lowDeviationFar, selection.position(1));
    }

    @Test void reusedSelectionRespectsLowerLimitAndKeepsNearestTargets() {
        TargetBlockIndex.Selection selection = new TargetBlockIndex.Selection();
        selection.prepare(4096);
        for (int x = 0; x < 500; x++) {
            selection.offer(new BlockPos(x, 0, 0), 0, x, pos -> true);
        }
        selection.sortAscending();

        selection.prepare(256);
        for (int x = 499; x >= 0; x--) {
            selection.offer(new BlockPos(x, 0, 0), 0, x, pos -> true);
        }
        selection.sortAscending();

        assertEquals(256, selection.size());
        assertEquals(new BlockPos(0, 0, 0), selection.position(0));
        assertEquals(new BlockPos(255, 0, 0), selection.position(255));
    }
}
