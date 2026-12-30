package com.showmethoseores.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.showmethoseores.config.ShowMeThoseOresConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;


public final class BlockSelectionScreen extends Screen {
    private static final int THEME = 0xFF94E4D3;
    private static final int THEME_LIGHTER = 0xFFCCFDEE;
    private static final int THEME_DARKER = 0xFF6F9292;
    private static final int FOREGROUND = 0xFFFFFFFF;
    private static final int FOREGROUND_DISABLED = 0xFFAAAAAA;
    private static final int BACKGROUND_LIGHT = 0x50000000;
    private static final int BACKGROUND_DEFAULT = 0x90000000;
    private static final int BACKGROUND_DARKER = 0xC0000000;
    private static final int BACKGROUND_HOVER = 0xE038B8A8;
    private static final int BACKGROUND_OVERLAY = 0x90000000;
    private static final int BACKGROUND_SELECTED = 0x602EA8A0;
    private static final int BUTTON_BORDER = 0x8000FFEE;
    private static final int ROW_SEPARATOR = 0x12FFFFFF;

    private static final int TOP_MARGIN = 8;
    private static final int SEARCH_HEIGHT = 22;
    private static final int HEADER_GAP = 6;
    private static final int COLUMN_GAP = 6;
    private static final int ROW_HEIGHT = 22;
    private static final int FOOTER_HEIGHT = 20;

    private static final Set<String> COMMON_ORES = Set.of(
            "minecraft:coal_ore",
            "minecraft:deepslate_coal_ore",
            "minecraft:iron_ore",
            "minecraft:deepslate_iron_ore",
            "minecraft:copper_ore",
            "minecraft:deepslate_copper_ore",
            "minecraft:gold_ore",
            "minecraft:deepslate_gold_ore",
            "minecraft:redstone_ore",
            "minecraft:deepslate_redstone_ore",
            "minecraft:emerald_ore",
            "minecraft:deepslate_emerald_ore",
            "minecraft:lapis_ore",
            "minecraft:deepslate_lapis_ore",
            "minecraft:diamond_ore",
            "minecraft:deepslate_diamond_ore",
            "minecraft:nether_gold_ore",
            "minecraft:nether_quartz_ore",
            "minecraft:ancient_debris"
    );

    private static volatile List<Block> allBlocksCache = List.of();

    private final Screen parent;
    private String query = "";
    private EditBox searchBox;
    private BlockList allBlocksList;
    private BlockList selectedBlocksList;
    private int panelX;
    private int panelWidth;
    private int columnWidth;
    private int rightColumnX;
    private int searchY;
    private int headerY;
    private int listTop;
    private int footerY;
    private int filteredCount;
    private int selectedCount;

    public BlockSelectionScreen(Screen parent) {
        super(Component.translatable("showmethoseores.selection.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(760, Math.max(260, this.width - 16));
        this.panelX = (this.width - this.panelWidth) / 2;
        this.columnWidth = (this.panelWidth - COLUMN_GAP) / 2;
        this.rightColumnX = this.panelX + this.columnWidth + COLUMN_GAP;
        this.searchY = TOP_MARGIN;
        this.headerY = this.searchY + SEARCH_HEIGHT + HEADER_GAP;
        this.listTop = this.headerY + ROW_HEIGHT;
        this.footerY = Math.max(this.listTop + 40, this.height - 26);
        int listHeight = Math.max(36, this.footerY - this.listTop - 4);

        this.searchBox = new EditBox(
                this.font,
                this.panelX + 8,
                this.searchY + 2,
                this.panelWidth - 16,
                18,
                Component.translatable("showmethoseores.selection.search")
        );
        this.searchBox.setBordered(false);
        this.searchBox.setMaxLength(64);
        this.searchBox.setTextColor(FOREGROUND);
        this.searchBox.setTextColorUneditable(FOREGROUND_DISABLED);
        this.searchBox.setHint(Component.translatable("showmethoseores.selection.search_hint"));
        this.searchBox.setValue(this.query);
        this.searchBox.setResponder(value -> {
            if (!value.equals(this.query)) {
                this.query = value;
                this.refreshLists();
            }
        });
        this.addRenderableWidget(this.searchBox);

        this.allBlocksList = new BlockList(
                this.minecraft, this.panelX, this.listTop, this.columnWidth, listHeight,
                false, this::selectBlock
        );
        this.selectedBlocksList = new BlockList(
                this.minecraft, this.rightColumnX, this.listTop, this.columnWidth, listHeight,
                true, this::unselectBlock
        );
        this.addRenderableWidget(this.allBlocksList);
        this.addRenderableWidget(this.selectedBlocksList);

        int commonWidth = 82;
        int clearWidth = 82;
        int doneWidth = 86;
        this.addRenderableWidget(new FlatButton(
                this.panelX, this.footerY, commonWidth, FOOTER_HEIGHT,
                Component.translatable("showmethoseores.selection.common_ores"),
                this::applyCommonOres
        ));
        this.addRenderableWidget(new FlatButton(
                this.panelX + commonWidth + 6, this.footerY, clearWidth, FOOTER_HEIGHT,
                Component.translatable("showmethoseores.selection.clear"),
                this::clearSelection
        ));
        this.addRenderableWidget(new FlatButton(
                this.rightColumnX + this.columnWidth - doneWidth, this.footerY, doneWidth, FOOTER_HEIGHT,
                CommonComponents.GUI_DONE,
                this::onClose
        ));

        this.refreshLists();
        this.setInitialFocus(this.searchBox);
    }

    private void refreshLists() {
        if (this.allBlocksList == null || this.selectedBlocksList == null) {
            return;
        }

        double leftScroll = this.allBlocksList.scrollAmount();
        double rightScroll = this.selectedBlocksList.scrollAmount();

        List<Block> filtered = this.filterBlocks(this.query);
        Set<String> selectedIds = ShowMeThoseOresConfig.getSelectedBlocks();
        List<Block> selected = new ArrayList<>();
        for (Block block : filtered) {
            if (selectedIds.contains(blockId(block))) {
                selected.add(block);
            }
        }

        this.filteredCount = filtered.size();
        this.selectedCount = selected.size();
        this.allBlocksList.setBlocks(filtered);
        this.selectedBlocksList.setBlocks(selected);
        this.allBlocksList.setScrollAmount(leftScroll);
        this.selectedBlocksList.setScrollAmount(rightScroll);
    }

    private void selectBlock(String id) {
        if (ShowMeThoseOresConfig.getSelectedBlocks().contains(id)) {
            return;
        }

        LinkedHashSet<String> updated = new LinkedHashSet<>(ShowMeThoseOresConfig.getSelectedBlocks());
        updated.add(id);
        ShowMeThoseOresConfig.setSelectedBlocks(updated);
        ShowMeThoseOresConfig.saveAndRebuild();
        this.refreshLists();
    }

    private void unselectBlock(String id) {
        if (!ShowMeThoseOresConfig.getSelectedBlocks().contains(id)) {
            return;
        }

        LinkedHashSet<String> updated = new LinkedHashSet<>(ShowMeThoseOresConfig.getSelectedBlocks());
        updated.remove(id);
        ShowMeThoseOresConfig.setSelectedBlocks(updated);
        ShowMeThoseOresConfig.saveAndRebuild();
        this.refreshLists();
    }

    private void applyCommonOres() {
        ShowMeThoseOresConfig.setSelectedBlocks(COMMON_ORES);
        ShowMeThoseOresConfig.saveAndRebuild();
        this.refreshLists();
    }

    private void clearSelection() {
        ShowMeThoseOresConfig.setSelectedBlocks(List.of());
        ShowMeThoseOresConfig.saveAndRebuild();
        this.refreshLists();
    }

    private List<Block> filterBlocks(String query) {
        List<Block> all = allBlocks();
        String needle = query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            return all;
        }

        List<Block> found = new ArrayList<>();
        for (Block block : all) {
            String name = block.getName().getString().toLowerCase(Locale.ROOT);
            String id = blockId(block).toLowerCase(Locale.ROOT);
            if (name.contains(needle) || id.contains(needle)) {
                found.add(block);
            }
        }
        return List.copyOf(found);
    }

    private static List<Block> allBlocks() {
        List<Block> cached = allBlocksCache;
        if (!cached.isEmpty()) {
            return cached;
        }

        synchronized (BlockSelectionScreen.class) {
            cached = allBlocksCache;
            if (cached.isEmpty()) {
                cached = StreamSupport.stream(BuiltInRegistries.BLOCK.spliterator(), false)
                        .filter(block -> !block.defaultBlockState().isAir())
                        .sorted(Comparator.comparing(block -> block.getName().getString().toLowerCase(Locale.ROOT)))
                        .toList();
                allBlocksCache = cached;
            }
            return cached;
        }
    }

    private static String blockId(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, BACKGROUND_OVERLAY);


        int searchRight = this.panelX + this.panelWidth;
        int searchBottom = this.searchY + SEARCH_HEIGHT;
        graphics.fill(this.panelX, this.searchY, searchRight, searchBottom, BACKGROUND_DARKER);
        drawOutline(graphics, this.panelX, this.searchY, searchRight, searchBottom, BUTTON_BORDER);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int leftHeaderX = this.panelX + 6;
        int rightHeaderX = this.rightColumnX + 6;
        int headerTextY = this.headerY + (ROW_HEIGHT - this.font.lineHeight) / 2;
        graphics.text(this.font,
                Component.translatable("showmethoseores.selection.all_blocks", this.filteredCount),
                leftHeaderX, headerTextY, THEME_LIGHTER);
        graphics.text(this.font,
                Component.translatable("showmethoseores.selection.selected_blocks", this.selectedCount),
                rightHeaderX, headerTextY, THEME_LIGHTER);


    }

    private static void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int right, int bottom, int color) {
        graphics.fill(x, y, right, y + 1, color);
        graphics.fill(x, bottom - 1, right, bottom, color);
        graphics.fill(x, y, x + 1, bottom, color);
        graphics.fill(right - 1, y, right, bottom, color);
    }

    @Override
    public void onClose() {
        ShowMeThoseOresConfig.saveAndRebuild();
        this.minecraft.gui.setScreen(this.parent);
    }

    private static final class BlockList extends ObjectSelectionList<BlockEntry> {
        private final boolean selectedPane;
        private final Consumer<String> clickHandler;

        private BlockList(Minecraft minecraft, int x, int y, int width, int height,
                          boolean selectedPane, Consumer<String> clickHandler) {
            super(minecraft, width, height, y, ROW_HEIGHT);
            this.setX(x);
            this.selectedPane = selectedPane;
            this.clickHandler = clickHandler;
        }

        private void setBlocks(List<Block> blocks) {
            this.clearEntries();
            for (Block block : blocks) {
                this.addEntry(new BlockEntry(block, this.selectedPane, this.clickHandler));
            }
        }

        @Override
        public int getRowWidth() {
            return Math.max(40, this.getWidth() - 20);
        }

        @Override
        protected int scrollBarX() {
            return this.getRight() - this.scrollbarWidth() - 4;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (this.scrollable()
                    && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && this.isOverScrollbar(event.x(), event.y())) {
                int thumbTop = this.scrollBarY();
                int thumbBottom = thumbTop + this.scrollerHeight();
                if (event.y() < thumbTop || event.y() >= thumbBottom) {
                    double travel = Math.max(1.0, this.getHeight() - this.scrollerHeight());
                    double ratio = Mth.clamp((event.y() - this.getY() - this.scrollerHeight() / 2.0) / travel, 0.0, 1.0);
                    this.setScrollAmount(ratio * this.maxScrollAmount());
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        protected void extractListBackground(GuiGraphicsExtractor graphics) {
            int right = this.getRight();
            int bottom = this.getBottom();
            graphics.fill(this.getX(), this.getY(), right, bottom, BACKGROUND_DARKER);
            drawOutline(graphics, this.getX(), this.getY(), right, bottom, BUTTON_BORDER);
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor graphics) {

        }

        @Override
        protected void extractSelection(GuiGraphicsExtractor graphics, BlockEntry entry, int outlineColor) {


        }
    }

    private static final class BlockEntry extends ObjectSelectionList.Entry<BlockEntry> {
        private final Block block;
        private final String id;
        private final String name;
        private final boolean selectedPane;
        private final Consumer<String> clickHandler;

        private BlockEntry(Block block, boolean selectedPane, Consumer<String> clickHandler) {
            this.block = block;
            this.id = blockId(block);
            this.name = block.getName().getString();
            this.selectedPane = selectedPane;
            this.clickHandler = clickHandler;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                   boolean hovered, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int left = this.getX();
            int top = this.getY();
            int right = left + this.getWidth();
            int bottom = top + this.getHeight();
            boolean selected = ShowMeThoseOresConfig.getSelectedBlocks().contains(this.id);

            int background = hovered ? BACKGROUND_HOVER : (selected ? BACKGROUND_SELECTED : BACKGROUND_LIGHT);
            graphics.fill(left, top, right, bottom, background);
            if (hovered) {
                graphics.fill(left, top, left + 3, bottom, THEME_LIGHTER);
            } else if (selected) {
                graphics.fill(left, top, left + 3, bottom, THEME);
            }
            graphics.fill(left, bottom - 1, right, bottom, ROW_SEPARATOR);

            int textY = top + (this.getHeight() - font.lineHeight) / 2;
            int padding = 8;
            int available = Math.max(30, right - left - padding * 2);
            int nameBudget = Math.max(24, available * 58 / 100);
            String nameText = font.plainSubstrByWidth(this.name, nameBudget);
            graphics.text(font, nameText, left + padding, textY, hovered || selected ? THEME_LIGHTER : FOREGROUND);

            int idBudget = available - font.width(nameText) - 10;
            if (idBudget >= 32) {
                String idText = font.plainSubstrByWidth(this.id, idBudget);
                graphics.text(
                        font,
                        idText,
                        right - padding - font.width(idText),
                        textY,
                        this.selectedPane ? THEME_DARKER : FOREGROUND_DISABLED
                );
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && this.isMouseOver(event.x(), event.y())) {
                this.clickHandler.accept(this.id);
                playButtonClick();
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (this.isFocused() && event.isSelection()) {
                this.clickHandler.accept(this.id);
                playButtonClick();
                return true;
            }
            return false;
        }

        @Override
        public Component getNarration() {
            return Component.translatable(
                    this.selectedPane
                            ? "showmethoseores.selection.narration.remove"
                            : "showmethoseores.selection.narration.add",
                    this.block.getName()
            );
        }

        private static void playButtonClick() {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F)
            );
        }
    }

    private static final class FlatButton extends AbstractWidget {
        private final Runnable action;

        private FlatButton(int x, int y, int width, int height, Component label, Runnable action) {
            super(x, y, width, height, label);
            this.action = action;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            this.isHovered = this.isMouseOver(mouseX, mouseY);
            int background = this.active
                    ? (this.isHovered ? BACKGROUND_HOVER : BACKGROUND_DEFAULT)
                    : 0x60000000;
            graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), background);
            if (this.isHovered || this.isFocused()) {
                drawOutline(graphics, this.getX(), this.getY(), this.getRight(), this.getBottom(), BUTTON_BORDER);
            }

            Font font = Minecraft.getInstance().font;
            graphics.centeredText(
                    font,
                    this.getMessage(),
                    this.getX() + this.getWidth() / 2,
                    this.getY() + (this.getHeight() - font.lineHeight) / 2,
                    this.active ? THEME_LIGHTER : FOREGROUND_DISABLED
            );
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (this.active && this.visible
                    && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                    && this.isMouseOver(event.x(), event.y())) {
                this.action.run();
                playButtonClick();
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (this.active && this.isFocused() && event.isSelection()) {
                this.action.run();
                playButtonClick();
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
        }

        private static void playButtonClick() {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F)
            );
        }
    }
}
