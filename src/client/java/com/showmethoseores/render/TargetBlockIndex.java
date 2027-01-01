package com.showmethoseores.render;

import com.showmethoseores.config.ModConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

public final class TargetBlockIndex {
    private record ChunkTargets(LevelChunk chunk, List<BlockPos> targets) {
    }

    private static final AtomicLong GENERATION = new AtomicLong();
    private static volatile ConcurrentHashMap<Long, ChunkTargets> chunks = new ConcurrentHashMap<>();

    private TargetBlockIndex() {
    }

    public static long generation() {
        return GENERATION.get();
    }

    public static void onChunkLoad(ClientLevel level, LevelChunk chunk) {
        chunks.put(chunk.getPos().pack(), new ChunkTargets(chunk, indexChunk(chunk)));
        GENERATION.incrementAndGet();
    }

    public static void onChunkUnload(ClientLevel level, LevelChunk chunk) {
        if (chunks.remove(chunk.getPos().pack()) != null) {
            GENERATION.incrementAndGet();
        }
    }

    public static void reset() {
        chunks = new ConcurrentHashMap<>();
        GENERATION.incrementAndGet();
    }

    public static void rebuildLoaded() {
        ConcurrentHashMap<Long, ChunkTargets> rebuilt = new ConcurrentHashMap<>();
        for (Map.Entry<Long, ChunkTargets> entry : chunks.entrySet()) {
            ChunkTargets old = entry.getValue();
            rebuilt.put(entry.getKey(), new ChunkTargets(old.chunk(), indexChunk(old.chunk())));
        }
        chunks = rebuilt;
        GENERATION.incrementAndGet();
    }

    public static void onBlockChanged(ClientLevel level, BlockPos pos, @Nullable BlockState oldState, BlockState newState) {
        TargetChange change = targetChange(oldState, newState);
        if (change == TargetChange.NONE) {
            return;
        }

        long key = ChunkPos.containing(pos).pack();
        ChunkTargets existing = chunks.get(key);
        if (existing == null) {
            return;
        }

        List<BlockPos> updated = new ArrayList<>(existing.targets());
        updated.remove(pos);
        if (change == TargetChange.ADD) {
            updated.add(pos.immutable());
        }
        chunks.put(key, new ChunkTargets(existing.chunk(), List.copyOf(updated)));
        GENERATION.incrementAndGet();
    }

    public static void selectNear(Vec3 camera, int radiusChunks, @Nullable Frustum frustum,
                                  int maxTargets, Selection output, Predicate<BlockPos> renderable) {
        output.prepare(maxTargets);
        Map<Long, ChunkTargets> snapshot = chunks;
        if (snapshot.isEmpty() || maxTargets <= 0) {
            return;
        }

        double radiusBlocks = radiusChunks * 16.0;
        double radiusSquared = radiusBlocks * radiusBlocks;
        int minChunkX = Math.floorDiv((int) Math.floor(camera.x - radiusBlocks), 16);
        int maxChunkX = Math.floorDiv((int) Math.floor(camera.x + radiusBlocks), 16);
        int minChunkZ = Math.floorDiv((int) Math.floor(camera.z - radiusBlocks), 16);
        int maxChunkZ = Math.floorDiv((int) Math.floor(camera.z + radiusBlocks), 16);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                ChunkTargets entry = snapshot.get(ChunkPos.pack(chunkX, chunkZ));
                if (entry == null) {
                    continue;
                }

                for (BlockPos pos : entry.targets()) {
                    double centerX = pos.getX() + 0.5;
                    double centerY = pos.getY() + 0.5;
                    double centerZ = pos.getZ() + 0.5;
                    double dx = centerX - camera.x;
                    double dy = centerY - camera.y;
                    double dz = centerZ - camera.z;
                    double distanceSquared = dx * dx + dy * dy + dz * dz;
                    if (distanceSquared > radiusSquared) {
                        continue;
                    }

                    if (frustum != null && !frustum.pointInFrustum(centerX, centerY, centerZ)) {
                        continue;
                    }

                    output.offer(pos, Math.abs(dx) + Math.abs(dy) + Math.abs(dz), distanceSquared, renderable);
                }
            }
        }
        output.sortAscending();
    }

    enum TargetChange { NONE, ADD, REMOVE }

    static TargetChange targetChange(@Nullable BlockState oldState, BlockState newState) {
        if (oldState == null || oldState == newState) return TargetChange.NONE;
        boolean newTarget = isTarget(newState);
        if (isTarget(oldState) == newTarget) return TargetChange.NONE;
        return newTarget ? TargetChange.ADD : TargetChange.REMOVE;
    }

    static boolean isTarget(BlockState state) {
        return state.getRenderShape() == RenderShape.MODEL && ModConfig.matches(state);
    }

    private static List<BlockPos> indexChunk(LevelChunk chunk) {
        List<BlockPos> targets = new ArrayList<>();
        chunk.findBlocks(TargetBlockIndex::isTarget,
                (pos, state) -> targets.add(pos.immutable()));
        return List.copyOf(targets);
    }

    public static final class Selection {
        private long[] positions = new long[0];
        private double[] priorities = new double[0];
        private double[] distances = new double[0];
        private int size;
        // Retained capacity can exceed the current frame's limit.
        private int limit;

        public int size() {
            return this.size;
        }

        public BlockPos position(int index) {
            return BlockPos.of(this.positions[index]);
        }

        void prepare(int capacity) {
            if (this.positions.length < capacity) {
                this.positions = new long[capacity];
                this.priorities = new double[capacity];
                this.distances = new double[capacity];
            }
            this.size = 0;
            this.limit = Math.max(0, capacity);
        }

        void offer(BlockPos pos, double priority, double distanceSquared, Predicate<BlockPos> renderable) {
            // Reject distant candidates before checking model geometry.
            if (this.size >= this.limit && (this.size == 0 || this.notBetterThanWorst(priority, distanceSquared))) {
                return;
            }
            if (!renderable.test(pos)) {
                return;
            }
            if (this.size < this.limit) {
                int index = this.size++;
                this.positions[index] = pos.asLong();
                this.priorities[index] = priority;
                this.distances[index] = distanceSquared;
                this.siftUp(index);
            } else {
                this.positions[0] = pos.asLong();
                this.priorities[0] = priority;
                this.distances[0] = distanceSquared;
                this.siftDown(0, this.size);
            }
        }

        void sortAscending() {
            int remaining = this.size;
            while (remaining > 1) {
                remaining--;
                this.swap(0, remaining);
                this.siftDown(0, remaining);
            }
        }

        private boolean notBetterThanWorst(double priority, double distanceSquared) {
            int priorityComparison = Double.compare(priority, this.priorities[0]);
            return priorityComparison > 0
                    || (priorityComparison == 0 && distanceSquared >= this.distances[0]);
        }

        private void siftUp(int index) {
            while (index > 0) {
                int parent = (index - 1) >>> 1;
                if (!this.worse(index, parent)) {
                    break;
                }
                this.swap(parent, index);
                index = parent;
            }
        }

        private void siftDown(int index, int length) {
            while (true) {
                int left = index * 2 + 1;
                if (left >= length) {
                    return;
                }

                int right = left + 1;
                int worst = right < length && this.worse(right, left) ? right : left;
                if (!this.worse(worst, index)) {
                    return;
                }
                this.swap(index, worst);
                index = worst;
            }
        }

        private boolean worse(int first, int second) {
            int priorityComparison = Double.compare(this.priorities[first], this.priorities[second]);
            return priorityComparison > 0
                    || (priorityComparison == 0 && this.distances[first] > this.distances[second]);
        }

        private void swap(int first, int second) {
            long packed = this.positions[first];
            this.positions[first] = this.positions[second];
            this.positions[second] = packed;
            double priority = this.priorities[first];
            this.priorities[first] = this.priorities[second];
            this.priorities[second] = priority;
            double distance = this.distances[first];
            this.distances[first] = this.distances[second];
            this.distances[second] = distance;
        }
    }
}