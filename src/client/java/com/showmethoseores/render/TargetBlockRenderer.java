package com.showmethoseores.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.showmethoseores.config.OutlineMode;
import com.showmethoseores.config.ModConfig;
import net.fabricmc.fabric.api.client.rendering.v1.FabricOrderedSubmitNodeCollector;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class TargetBlockRenderer {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float OUTLINE_WIDTH = 1.75F;
    private static final int MAX_CACHED_STATES = 4096;

    private static final Map<BlockState, CachedModel> MODEL_CACHE = new HashMap<>();
    private static final TargetBlockIndex.Selection SELECTION = new TargetBlockIndex.Selection();

    private TargetBlockRenderer() {
    }

    public static void onCollectSubmits(LevelRenderContext context) {
        if (!ModConfig.isEnabled()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || context.levelState().cameraRenderState == null) {
            return;
        }

        BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();
        BlockColors colors = minecraft.getBlockColors();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        Frustum frustum = context.levelState().cameraRenderState.cullFrustum;
        TargetBlockIndex.selectNear(
                camera,
                ModConfig.getRenderDistanceChunks(),
                frustum,
                ModConfig.getMaxVisibleBlocks(),
                SELECTION,
                geometryFilter(level, models, colors)
        );
        if (SELECTION.size() == 0) {
            return;
        }

        SubmitNodeCollector baseCollector = context.submitNodeCollector();
        FabricOrderedSubmitNodeCollector collector = (FabricOrderedSubmitNodeCollector) baseCollector.order(0);
        int tintColor = (Math.round(ModConfig.getOpacityPercent() * 2.55F) << 24) | 0x00FFFFFF;
        boolean drawOutline = ModConfig.getOutlineMode() == OutlineMode.ON;

        BatchGeometry geometry = new BatchGeometry(
                level,
                camera,
                models,
                colors,
                tintColor,
                drawOutline,
                ModConfig.getOutlineColor().argb()
        );
        PoseStack.Pose identityPose = context.poseStack().last().copy();

        // Submit after world geometry so targets remain visible through blocks.
        collector.submitCustom(
                SubmitRenderPhases.ALWAYS_ON_TOP,
                new CustomFeatureRenderer.Submit(
                        identityPose,
                        RenderTypes.translucentMovingBlock(),
                        geometry::emitBlocks
                )
        );

        if (drawOutline) {
            collector.submitCustom(
                    SubmitRenderPhases.ALWAYS_ON_TOP,
                    new CustomFeatureRenderer.Submit(
                            identityPose,
                            RenderTypes.linesTranslucent(),
                            geometry::emitOutlines
                    )
            );
        }
    }

    private static CachedModel getCachedModel(BlockStateModelSet models, BlockColors blockColors, BlockState state) {
        BlockStateModel model = models.get(state);
        CachedModel cached = MODEL_CACHE.get(state);
        if (cached != null && cached.model() == model) {
            return cached;
        }

        if (MODEL_CACHE.size() >= MAX_CACHED_STATES) {
            MODEL_CACHE.clear();
        }

        List<BlockStateModelPart> parts = new ArrayList<>();
        RandomSource random = RandomSource.create(state.getSeed(BlockPos.ZERO));
        model.collectParts(random, parts);

        List<BlockTintSource> tintSources = blockColors.getTintSources(state);
        int[] tints = new int[tintSources.size()];
        for (int i = 0; i < tintSources.size(); i++) {
            tints[i] = tintSources.get(i).color(state);
        }

        boolean hasGeometry = false;
        for (BlockStateModelPart part : parts) {
            if (!part.getQuads(null).isEmpty()) hasGeometry = true;
            for (Direction direction : Direction.values()) {
                if (!part.getQuads(direction).isEmpty()) hasGeometry = true;
            }
        }
        CachedModel result = new CachedModel(model, List.copyOf(parts), tints, hasGeometry);
        MODEL_CACHE.put(state, result);
        return result;
    }

    public static Predicate<BlockPos> geometryFilter(ClientLevel level, BlockStateModelSet models, BlockColors colors) {
        return pos -> hasGeometry(models, colors, level.getBlockState(pos));
    }

    private static boolean hasGeometry(BlockStateModelSet models, BlockColors colors, BlockState state) {
        if (state.getRenderShape() != RenderShape.MODEL) return false;
        return getCachedModel(models, colors, state).hasGeometry();
    }

    private record CachedModel(BlockStateModel model, List<BlockStateModelPart> parts, int[] tints, boolean hasGeometry) {
    }

    private static final class BatchGeometry {
        private final ClientLevel level;
        private final Vec3 camera;
        private final BlockStateModelSet models;
        private final BlockColors blockColors;
        private final int baseTintColor;
        private final boolean drawOutline;
        private final int outlineColor;
        private final PoseStack localPose = new PoseStack();
        private final QuadInstance quadInstance = new QuadInstance();
        private final Vector3f normal = new Vector3f();

        private BatchGeometry(ClientLevel level, Vec3 camera, BlockStateModelSet models,
                              BlockColors blockColors, int baseTintColor, boolean drawOutline,
                              int outlineColor) {
            this.level = level;
            this.camera = camera;
            this.models = models;
            this.blockColors = blockColors;
            this.baseTintColor = baseTintColor;
            this.drawOutline = drawOutline;
            this.outlineColor = outlineColor;
            this.quadInstance.setLightCoords(FULL_BRIGHT);
            this.quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        }

        private void emitBlocks(PoseStack.Pose ignoredBasePose, VertexConsumer consumer) {
            this.quadInstance.setLightCoords(FULL_BRIGHT);
            this.quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);

            for (int index = SELECTION.size() - 1; index >= 0; index--) {
                BlockPos pos = SELECTION.position(index);
                BlockState state = this.modelState(pos);
                if (state == null) {
                    continue;
                }

                CachedModel cached = getCachedModel(this.models, this.blockColors, state);
                if (cached.parts().isEmpty()) {
                    continue;
                }

                Vec3 offset = state.getOffset(pos);
                double blockCenterX = pos.getX() + 0.5 + offset.x;
                double blockCenterY = pos.getY() + 0.5 + offset.y;
                double blockCenterZ = pos.getZ() + 0.5 + offset.z;
                double relativeX = this.camera.x - blockCenterX;
                double relativeY = this.camera.y - blockCenterY;
                double relativeZ = this.camera.z - blockCenterZ;
                boolean cameraInsideBlock = Math.abs(relativeX) <= 0.5
                        && Math.abs(relativeY) <= 0.5
                        && Math.abs(relativeZ) <= 0.5;

                PoseStack.Pose pose = this.preparePose(pos, offset);

                for (BlockStateModelPart part : cached.parts()) {
                    for (Direction direction : Direction.values()) {
                        if (!cameraInsideBlock && !facesCamera(direction, relativeX, relativeY, relativeZ)) {
                            continue;
                        }

                        for (BakedQuad quad : part.getQuads(direction)) {
                            this.putQuad(consumer, pose, quad, cached.tints());
                        }
                    }

                    for (BakedQuad quad : part.getQuads(null)) {
                        this.putQuad(consumer, pose, quad, cached.tints());
                    }
                }

                this.localPose.popPose();
            }
        }

        private void putQuad(VertexConsumer consumer, PoseStack.Pose pose, BakedQuad quad, int[] tints) {
            int tintIndex = quad.materialInfo().tintIndex();
            boolean useTintLayer = tintIndex >= 0 && tintIndex < tints.length;
            this.quadInstance.setColor(useTintLayer
                    ? ARGB.multiply(this.baseTintColor, tints[tintIndex])
                    : this.baseTintColor);
            consumer.putBakedQuad(pose, quad, this.quadInstance);
        }

        private void emitOutlines(PoseStack.Pose ignoredBasePose, VertexConsumer consumer) {
            if (!this.drawOutline) {
                return;
            }

            for (int index = SELECTION.size() - 1; index >= 0; index--) {
                BlockPos pos = SELECTION.position(index);
                BlockState state = this.modelState(pos);
                if (state == null) {
                    continue;
                }

                VoxelShape shape = state.getShape(this.level, pos);
                if (shape.isEmpty()) {
                    continue;
                }

                Vec3 offset = state.getOffset(pos);
                PoseStack.Pose pose = this.preparePose(pos, offset);

                shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                    this.normal.set((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
                    consumer.addVertex(pose, (float) x1, (float) y1, (float) z1)
                            .setColor(this.outlineColor)
                            .setNormal(pose, this.normal)
                            .setLineWidth(OUTLINE_WIDTH);
                    consumer.addVertex(pose, (float) x2, (float) y2, (float) z2)
                            .setColor(this.outlineColor)
                            .setNormal(pose, this.normal)
                            .setLineWidth(OUTLINE_WIDTH);
                });
                this.localPose.popPose();
            }
        }

        private BlockState modelState(BlockPos pos) {
            BlockState state = this.level.getBlockState(pos);
            return state.getRenderShape() == RenderShape.MODEL ? state : null;
        }

        private PoseStack.Pose preparePose(BlockPos pos, Vec3 offset) {
            this.localPose.pushPose();
            this.localPose.translate(
                    pos.getX() - this.camera.x + offset.x,
                    pos.getY() - this.camera.y + offset.y,
                    pos.getZ() - this.camera.z + offset.z
            );
            return this.localPose.last();
        }

        private static boolean facesCamera(Direction direction, double relativeX, double relativeY, double relativeZ) {
            return direction.getStepX() * relativeX
                    + direction.getStepY() * relativeY
                    + direction.getStepZ() * relativeZ > 0.0;
        }
    }
}
