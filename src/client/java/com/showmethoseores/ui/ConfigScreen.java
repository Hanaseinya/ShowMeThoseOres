package com.showmethoseores.ui;

import com.showmethoseores.config.OutlineColor;
import com.showmethoseores.config.OutlineMode;
import com.showmethoseores.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;


public final class ConfigScreen extends Screen {
    private static final int COLOR_TEXT = 0xFFF4F7FB;
    private static final int COLOR_SUBTEXT = 0xFFB8C4D9;
    private static final int COLOR_PANEL = 0xAA101827;

    private final Screen parent;
    private int panelX;
    private int panelY;
    private int panelWidth;

    public ConfigScreen(Screen parent) {
        super(Component.translatable("showmethoseores.screen.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(420, this.width - 32);
        this.panelX = (this.width - this.panelWidth) / 2;
        int rowY = Math.max(40, Math.min(70, this.height / 2 - 108));
        int rowHeight = 20;
        int gap = 6;
        int halfWidth = (this.panelWidth - 6) / 2;

        this.addRenderableWidget(CycleButton.onOffBuilder(ModConfig.isEnabled())
                .create(this.panelX, rowY, this.panelWidth, rowHeight,
                        Component.translatable("showmethoseores.config.enabled"),
                        (button, value) -> ModConfig.setEnabled(value)));
        rowY += rowHeight + gap;

        this.addRenderableWidget(new AbstractSliderButton(this.panelX, rowY, halfWidth, rowHeight, Component.empty(),
                ModConfig.rangePosition(ModConfig.getRenderDistanceChunks(), ModConfig.MIN_RENDER_DISTANCE_CHUNKS, ModConfig.MAX_RENDER_DISTANCE_CHUNKS)) {
            {
                this.updateMessage();
            }

            @Override
            protected void updateMessage() {
                int chunks = ModConfig.rangeValue(this.value, ModConfig.MIN_RENDER_DISTANCE_CHUNKS, ModConfig.MAX_RENDER_DISTANCE_CHUNKS, 1);
                this.setMessage(Component.translatable("showmethoseores.config.distance_value", chunks));
            }

            @Override
            protected void applyValue() {
                int chunks = ModConfig.rangeValue(this.value, ModConfig.MIN_RENDER_DISTANCE_CHUNKS, ModConfig.MAX_RENDER_DISTANCE_CHUNKS, 1);
                ModConfig.setRenderDistanceChunks(chunks);
            }
        });

        this.addRenderableWidget(new AbstractSliderButton(this.panelX + this.panelWidth - halfWidth, rowY,
                halfWidth, rowHeight, Component.empty(),
                ModConfig.rangePosition(ModConfig.getOpacityPercent(), ModConfig.MIN_OPACITY_PERCENT, ModConfig.MAX_OPACITY_PERCENT)) {
            {
                this.updateMessage();
            }

            @Override
            protected void updateMessage() {
                int percent = ModConfig.rangeValue(this.value, ModConfig.MIN_OPACITY_PERCENT, ModConfig.MAX_OPACITY_PERCENT, ModConfig.OPACITY_STEP);
                this.setMessage(Component.translatable("showmethoseores.config.opacity_value", percent));
            }

            @Override
            protected void applyValue() {
                int percent = ModConfig.rangeValue(this.value, ModConfig.MIN_OPACITY_PERCENT, ModConfig.MAX_OPACITY_PERCENT, ModConfig.OPACITY_STEP);
                ModConfig.setOpacityPercent(percent);
            }
        });
        rowY += rowHeight + gap;

        this.addRenderableWidget(new AbstractSliderButton(this.panelX, rowY, this.panelWidth, rowHeight, Component.empty(),
                ModConfig.rangePosition(ModConfig.getMaxVisibleBlocks(), ModConfig.MIN_VISIBLE_BLOCKS, ModConfig.MAX_VISIBLE_BLOCKS)) {
            {
                this.updateMessage();
            }

            @Override
            protected void updateMessage() {
                int blocks = ModConfig.rangeValue(this.value, ModConfig.MIN_VISIBLE_BLOCKS, ModConfig.MAX_VISIBLE_BLOCKS, ModConfig.VISIBLE_BLOCKS_STEP);
                this.setMessage(Component.translatable("showmethoseores.config.max_blocks_value", blocks));
            }

            @Override
            protected void applyValue() {
                int blocks = ModConfig.rangeValue(this.value, ModConfig.MIN_VISIBLE_BLOCKS, ModConfig.MAX_VISIBLE_BLOCKS, ModConfig.VISIBLE_BLOCKS_STEP);
                ModConfig.setMaxVisibleBlocks(blocks);
            }
        });
        rowY += rowHeight + gap;


        this.addRenderableWidget(CycleButton.<OutlineMode>builder(OutlineMode::displayName,
                        ModConfig.getOutlineMode())
                .withValues(OutlineMode.values())
                .create(this.panelX, rowY, halfWidth, rowHeight,
                        Component.translatable("showmethoseores.config.outline_mode"),
                        (button, value) -> ModConfig.setOutlineMode(value)));

        this.addRenderableWidget(CycleButton.<OutlineColor>builder(OutlineColor::displayName,
                        ModConfig.getOutlineColor())
                .withValues(OutlineColor.values())
                .create(this.panelX + this.panelWidth - halfWidth, rowY, halfWidth, rowHeight,
                        Component.translatable("showmethoseores.config.outline_color"),
                        (button, value) -> ModConfig.setOutlineColor(value)));
        rowY += rowHeight + gap;

        this.addRenderableWidget(Button.builder(Component.translatable("showmethoseores.config.select_blocks"),
                        button -> this.minecraft.gui.setScreen(new BlockSelectionScreen(this)))
                .bounds(this.panelX, rowY, halfWidth, rowHeight)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("showmethoseores.config.reset"),
                        button -> {
                            ModConfig.resetDefaults();
                            this.rebuildWidgets();
                        })
                .bounds(this.panelX + this.panelWidth - halfWidth, rowY, halfWidth, rowHeight)
                .build());

        int doneWidth = 200;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds((this.width - doneWidth) / 2, Math.max(rowY + 36, this.height - 34), doneWidth, rowHeight)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelTop = Math.max(16, this.height / 2 - 142);
        int panelBottom = Math.min(this.height - 44, Math.max(panelTop + 190, this.height / 2 + 142));
        graphics.fill(this.panelX - 12, panelTop, this.panelX + this.panelWidth + 12, panelBottom, COLOR_PANEL);
        graphics.centeredText(this.font, this.title, this.width / 2, panelTop + 12, COLOR_TEXT);
        graphics.centeredText(this.font, Component.translatable("showmethoseores.screen.subtitle"),
                this.width / 2, panelTop + 27, COLOR_SUBTEXT);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        ModConfig.save();
        this.minecraft.gui.setScreen(this.parent);
    }
}
