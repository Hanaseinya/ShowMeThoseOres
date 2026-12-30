package com.showmethoseores.integration.sodium;

import com.showmethoseores.ShowMeThoseOresClient;
import com.showmethoseores.ui.BlockSelectionScreen;
import com.showmethoseores.config.OutlineColor;
import com.showmethoseores.config.OutlineMode;
import com.showmethoseores.config.ModConfig;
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


public final class SodiumConfig implements ConfigEntryPoint {
    private static final String NS = ShowMeThoseOresClient.MOD_ID;

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NS, path);
    }

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        StorageEventHandler storage = ModConfig::save;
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
                        .setDefaultValue(ModConfig.DEFAULT_ENABLED)
                        .setBinding(ModConfig::setEnabled, ModConfig::isEnabled)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("render_distance"))
                        .setName(Component.translatable("showmethoseores.option.render_distance"))
                        .setTooltip(Component.translatable("showmethoseores.option.render_distance.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ModConfig.DEFAULT_RENDER_DISTANCE_CHUNKS)
                        .setRange(ModConfig.MIN_RENDER_DISTANCE_CHUNKS,
                                ModConfig.MAX_RENDER_DISTANCE_CHUNKS, 1)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.chunks", value))
                        .setBinding(ModConfig::setRenderDistanceChunks,
                                ModConfig::getRenderDistanceChunks)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("opacity"))
                        .setName(Component.translatable("showmethoseores.option.opacity"))
                        .setTooltip(Component.translatable("showmethoseores.option.opacity.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ModConfig.DEFAULT_OPACITY_PERCENT)
                        .setRange(ModConfig.MIN_OPACITY_PERCENT,
                                ModConfig.MAX_OPACITY_PERCENT, ModConfig.OPACITY_STEP)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.percent", value))
                        .setBinding(ModConfig::setOpacityPercent,
                                ModConfig::getOpacityPercent)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createIntegerOption(id("max_visible_blocks"))
                        .setName(Component.translatable("showmethoseores.option.max_visible_blocks"))
                        .setTooltip(Component.translatable("showmethoseores.option.max_visible_blocks.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ModConfig.DEFAULT_MAX_VISIBLE_BLOCKS)
                        .setRange(ModConfig.MIN_VISIBLE_BLOCKS,
                                ModConfig.MAX_VISIBLE_BLOCKS, ModConfig.VISIBLE_BLOCKS_STEP)
                        .setValueFormatter(value -> Component.translatable("showmethoseores.value.blocks", value))
                        .setBinding(ModConfig::setMaxVisibleBlocks,
                                ModConfig::getMaxVisibleBlocks)
                        .setImpact(OptionImpact.MEDIUM))
        );

        page.addOptionGroup(builder.createOptionGroup()

                .addOption(builder.createEnumOption(id("outline_mode"), OutlineMode.class)
                        .setName(Component.translatable("showmethoseores.option.outline_mode"))
                        .setTooltip(Component.translatable("showmethoseores.option.outline_mode.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ModConfig.DEFAULT_OUTLINE_MODE)
                        .setElementNameProvider(OutlineMode::displayName)
                        .setBinding(ModConfig::setOutlineMode, ModConfig::getOutlineMode)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createEnumOption(id("outline_color"), OutlineColor.class)
                        .setName(Component.translatable("showmethoseores.option.outline_color"))
                        .setTooltip(Component.translatable("showmethoseores.option.outline_color.tooltip"))
                        .setStorageHandler(storage)
                        .setDefaultValue(ModConfig.DEFAULT_OUTLINE_COLOR)
                        .setElementNameProvider(OutlineColor::displayName)
                        .setBinding(ModConfig::setOutlineColor, ModConfig::getOutlineColor)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createExternalButtonOption(id("select_blocks"))
                        .setName(Component.translatable("showmethoseores.option.select_blocks"))
                        .setTooltip(Component.translatable("showmethoseores.option.select_blocks.tooltip"))
                        .setScreenConsumer(screen -> Minecraft.getInstance().gui.setScreen(new BlockSelectionScreen(screen))))
        );

        modOptions.addPage(page);
    }
}
