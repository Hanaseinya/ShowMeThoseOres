package com.showmethoseores.client.integration.sodium;

import com.showmethoseores.client.ShowMeThoseOresClient;
import com.showmethoseores.client.ui.BlockSelectionScreen;
import com.showmethoseores.config.OutlineColor;
import com.showmethoseores.config.OutlineMode;
import com.showmethoseores.config.ShowMeThoseOresConfig;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ModOptionsBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;


public final class ShowMeThoseOresSodiumConfig implements ConfigEntryPoint {
    private static final String NS = ShowMeThoseOresClient.MOD_ID;

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NS, path);
    }

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        StorageEventHandler storage = ShowMeThoseOresConfig::save;
        ModOptionsBuilder modOptions = builder.registerOwnModOptions()
                .setColorTheme(builder.createColorTheme().setFullThemeRGB(0x2EA8A0, 0x64D8CE, 0x1F6965))
                .setNonTintedIcon(ShowMeThoseOresClient.ICON_ID);

        OptionPageBuilder page = builder.createOptionPage()
                .setName(Component.translatable("showmethoseores.sodium.page"));

        page.addOptionGroup(builder.createOptionGroup()
                .addOption(builder.createBooleanOption(id("enabled"))
                        .setName(Component.translatable("showmethoseores.option.enabled"))
                        .setTooltip(Component.translatable("showmethoseores.option.enabled.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_ENABLED)
                        .setBinding(ShowMeThoseOresConfig::setEnabled, ShowMeThoseOresConfig::isEnabled)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("render_distance"))
                        .setName(Component.translatable("showmethoseores.option.render_distance"))
                        .setTooltip(Component.translatable("showmethoseores.option.render_distance.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_RENDER_DISTANCE_CHUNKS)
                        .setRange(ShowMeThoseOresConfig.MIN_RENDER_DISTANCE_CHUNKS,
                                ShowMeThoseOresConfig.MAX_RENDER_DISTANCE_CHUNKS, 1)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.chunks", value))
                        .setBinding(ShowMeThoseOresConfig::setRenderDistanceChunks,
                                ShowMeThoseOresConfig::getRenderDistanceChunks)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("opacity"))
                        .setName(Component.translatable("showmethoseores.option.opacity"))
                        .setTooltip(Component.translatable("showmethoseores.option.opacity.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_OPACITY_PERCENT)
                        .setRange(ShowMeThoseOresConfig.MIN_OPACITY_PERCENT,
                                ShowMeThoseOresConfig.MAX_OPACITY_PERCENT, ShowMeThoseOresConfig.OPACITY_STEP)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.percent", value))
                        .setBinding(ShowMeThoseOresConfig::setOpacityPercent,
                                ShowMeThoseOresConfig::getOpacityPercent)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("max_visible_blocks"))
                        .setName(Component.translatable("showmethoseores.option.max_visible_blocks"))
                        .setTooltip(Component.translatable("showmethoseores.option.max_visible_blocks.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_MAX_VISIBLE_BLOCKS)
                        .setRange(ShowMeThoseOresConfig.MIN_VISIBLE_BLOCKS,
                                ShowMeThoseOresConfig.MAX_VISIBLE_BLOCKS, ShowMeThoseOresConfig.VISIBLE_BLOCKS_STEP)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.blocks", value))
                        .setBinding(ShowMeThoseOresConfig::setMaxVisibleBlocks,
                                ShowMeThoseOresConfig::getMaxVisibleBlocks)
                        .setImpact(OptionImpact.MEDIUM))
        );

        page.addOptionGroup(builder.createOptionGroup()

                .addOption(builder.createEnumOption(id("outline_mode"), OutlineMode.class)
                        .setName(Component.translatable("showmethoseores.option.outline_mode"))
                        .setTooltip(Component.translatable("showmethoseores.option.outline_mode.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_OUTLINE_MODE)
                        .setElementNameProvider(OutlineMode::displayName)
                        .setBinding(ShowMeThoseOresConfig::setOutlineMode, ShowMeThoseOresConfig::getOutlineMode)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createEnumOption(id("outline_color"), OutlineColor.class)
                        .setName(Component.translatable("showmethoseores.option.outline_color"))
                        .setTooltip(Component.translatable("showmethoseores.option.outline_color.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ShowMeThoseOresConfig.DEFAULT_OUTLINE_COLOR)
                        .setElementNameProvider(OutlineColor::displayName)
                        .setBinding(ShowMeThoseOresConfig::setOutlineColor, ShowMeThoseOresConfig::getOutlineColor)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createExternalButtonOption(id("select_blocks"))
                        .setName(Component.translatable("showmethoseores.option.select_blocks"))
                        .setTooltip(Component.translatable("showmethoseores.option.select_blocks.tooltip"))
                        .setScreenConsumer(screen -> Minecraft.getInstance().gui.setScreen(new BlockSelectionScreen(screen))))
        );

        modOptions.addPage(page);
    }
}
