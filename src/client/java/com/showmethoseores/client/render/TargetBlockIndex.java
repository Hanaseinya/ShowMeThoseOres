package com.showmethoseores.client.render;

import com.showmethoseores.config.ShowMeThoseOresConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


public final class TargetBlockIndex {
    public record TargetBlock(BlockPos pos, BlockState state) {
    }

    private record ChunkTargets(LevelChunk chunk, List<TargetBlock> targets) {
    }

    private static volatile ConcurrentHashMap<Long, ChunkTargets> chunks = new ConcurrentHashMap<>();

    private TargetBlockIndex() {
    }

    public static void onChunkLoad(ClientLevel level, LevelChunk chunk) {
        chunks.put(chunk.getPos().pack(), new ChunkTargets(chunk, indexChunk(chunk)));
    }

    public static void onChunkUnload(ClientLevel level, LevelChunk chunk) {
        chunks.remove(chunk.getPos().pack());
    }

    public static void reset() {
        chunks = new ConcurrentHashMap<>();
    }

    public static void rebuildLoaded() {
        ConcurrentHashMap<Long, ChunkTargets> rebuilt = new ConcurrentHashMap<>();
        for (Map.Entry<Long, ChunkTargets> entry : chunks.entrySet()) {
            ChunkTargets old = entry.getValue();
            rebuilt.put(entry.getKey(), new ChunkTargets(old.chunk(), indexChunk(old.chunk())));
        }
        chunks = rebuilt;
    }

    public static void onBlockChanged(ClientLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (oldState == newState) {
            return;
        }

        long key = ChunkPos.containing(pos).pack();
        ChunkTargets existing = chunks.get(key);
        if (existing == null) {
            return;
        }

        List<TargetBlock> updated = new ArrayList<>(existing.targets());
        updated.removeIf(target -> target.pos().equals(pos));
        if (ShowMeThoseOresConfig.matches(newState)) {
            updated.add(new TargetBlock(pos.immutable(), newState));
        }
        chunks.put(key, new ChunkTargets(existing.chunk(), List.copyOf(updated)));
    }


    public static void selectNear(Vec3 camera, int radiusChunks, @Nullable Frustum frustum,
                                  int maxTargets, Selection output) {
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

                for (TargetBlock target : entry.targets()) {
                    BlockPos pos = target.pos();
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

                    output.offer(pos.asLong(), distanceSquared);
                }
            }
        }
        output.sortAscending();
    }

    private static List<TargetBlock> indexChunk(LevelChunk chunk) {
        List<TargetBlock> targets = new ArrayList<>();
        chunk.findBlocks(ShowMeThoseOresConfig::matches,
                (pos, state) -> targets.add(new TargetBlock(pos.immutable(), state)));
        return List.copyOf(targets);
    }


    public static final class Selection {
        private long[] positions = new long[0];
        private double[] distances = new double[0];
        private int size;

        public int size() {
            return this.size;
        }

        public BlockPos position(int index) {
            return BlockPos.of(this.positions[index]);
        }

        private void prepare(int capacity) {
            if (this.positions.length < capacity) {
                this.positions = new long[capacity];
                this.distances = new double[capacity];
            }
            this.size = 0;
        }

        private void offer(long packedPos, double distanceSquared) {
            if (this.size < this.positions.length) {
                int index = this.size++;
                this.positions[index] = packedPos;
                this.distances[index] = distanceSquared;
                this.siftUp(index);
            } else if (this.size > 0 && distanceSquared < this.distances[0]) {
                this.positions[0] = packedPos;
                this.distances[0] = distanceSquared;
                this.siftDown(0, this.size);
            }
        }

        private void sortAscending() {
            int remaining = this.size;
            while (remaining > 1) {
                remaining--;
                this.swap(0, remaining);
                this.siftDown(0, remaining);
            }
        }

        private void siftUp(int index) {
            while (index > 0) {
                int parent = (index - 1) >>> 1;
                if (this.distances[parent] >= this.distances[index]) {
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
                int largest = right < length && this.distances[right] > this.distances[left] ? right : left;
                if (this.distances[index] >= this.distances[largest]) {
                    return;
                }
                this.swap(index, largest);
                index = largest;
            }
        }

        private void swap(int first, int second) {
            long packed = this.positions[first];
            this.positions[first] = this.positions[second];
            this.positions[second] = packed;
            double distance = this.distances[first];
            this.distances[first] = this.distances[second];
            this.distances[second] = distance;
        }
    }
}
