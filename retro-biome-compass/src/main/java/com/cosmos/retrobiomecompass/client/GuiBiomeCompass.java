package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.BiomeNames;
import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import com.cosmos.retrobiomecompass.Tags;
import com.cosmos.retrobiomecompass.history.BiomeHistoryData;
import com.cosmos.retrobiomecompass.item.CompassSkipVisited;
import com.cosmos.retrobiomecompass.item.CompassTarget;
import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import com.cosmos.retrobiomecompass.network.MessageClearHistory;
import com.cosmos.retrobiomecompass.network.MessageLocate;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrobiomecompass.network.MessageSetOptions;
import com.cosmos.retrobiomecompass.network.MessageTeleport;
import com.cosmos.retrolocater.api.BiomeStatus;
import com.cosmos.retrolocater.locate.BiomeLocator;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pick the biome the compass should point to (1.7.10). Each row shows mod, status, climate, and visited count.
 */
public class GuiBiomeCompass extends GuiScreen {

    private static final int LOCATE = 0;
    private static final int TELEPORT = 1;
    private static final int SORT = 2;
    private static final int CANCEL = 3;
    private static final int SKIP_VISITED = 4;
    private static final int CLEAR_HISTORY = 5;

    private static String lastSearch = "";
    private static int lastDimension = Integer.MIN_VALUE;
    private static WeakReference<World> lastWorld = new WeakReference<>(null);

    private final boolean canTeleport;
    private final boolean historyEnabled;
    private int totalVisited;
    private boolean skipVisited;
    private final List<Row> rows = new ArrayList<>();
    private final List<Row> shown = new ArrayList<>();
    private boolean sortByMod;
    private int selected = -1;
    private boolean initialRestoreDone;

    private GuiTextField search;
    private String hoveredDetail;
    private static final String ELLIPSIS = "...";
    private RowList list;
    private GuiButton locateButton;
    @Nullable
    private GuiButton teleportButton;
    private GuiButton sortButton;
    @Nullable
    private GuiButton skipVisitedButton;
    @Nullable
    private GuiButton clearHistoryButton;

    public GuiBiomeCompass(MessageOpenCompass message) {
        canTeleport = message.canTeleport();
        historyEnabled = message.isHistoryEnabled();
        totalVisited = message.getTotalVisited();
        skipVisited = CompassSkipVisited.isEnabled(Minecraft.getMinecraft().thePlayer.getHeldItem());
        sortByMod = RetroBiomeCompassConfig.client.sortByMod;
        for (MessageOpenCompass.Entry entry : message.getEntries()) {
            rows.add(new Row(entry));
        }
    }

    public void updateFromServer(MessageOpenCompass message) {
        String selectedId = selected >= 0 && selected < shown.size() ? shown.get(selected).id : null;
        totalVisited = message.getTotalVisited();
        rows.clear();
        for (MessageOpenCompass.Entry entry : message.getEntries()) {
            rows.add(new Row(entry));
        }
        refresh();
        if (selectedId != null) {
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).id.equals(selectedId)) {
                    selected = i;
                    break;
                }
            }
        }
        updateButtons();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        boolean restored = search == null;
        String text = restored ? restoredSearch() : search.getText();
        search = new GuiTextField(fontRendererObj, width / 2 - 150, 22, 300, 18);
        search.setText(text);
        search.setFocused(true);
        int listTop = historyEnabled ? 68 : 46;
        list = new RowList(mc, width, height, listTop, height - 36, mc.gameSettings.advancedItemTooltips ? 32 : 22);
        buttonList.clear();
        locateButton = addBtn(new GuiButton(LOCATE, 0, height - 28, 0, 20, I18n.format(Tags.MOD_ID + ".gui.locate")));
        teleportButton = null;
        if (canTeleport) {
            teleportButton = addBtn(new GuiButton(TELEPORT, 0, height - 28, 0, 20, I18n.format(Tags.MOD_ID + ".gui.teleport")));
        }
        sortButton = addBtn(new GuiButton(SORT, 0, height - 28, 0, 20, ""));
        addBtn(new GuiButton(CANCEL, 0, height - 28, 0, 20, I18n.format("gui.cancel")));
        int bottomCount = buttonList.size();
        int buttonWidth = (308 - 4 * (bottomCount - 1)) / bottomCount;
        for (int i = 0; i < bottomCount; i++) {
            GuiButton btn = (GuiButton) buttonList.get(i);
            btn.xPosition = width / 2 - 154 + i * (buttonWidth + 4);
            btn.width = buttonWidth;
        }
        skipVisitedButton = null;
        clearHistoryButton = null;
        if (historyEnabled) {
            skipVisitedButton = addBtn(new GuiButton(SKIP_VISITED, width / 2 - 154, 44, 152, 20, skipVisitedLabel()));
            clearHistoryButton = addBtn(new GuiButton(CLEAR_HISTORY, width / 2 + 2, 44, 152, 20, ""));
        }
        refresh();
        if (!initialRestoreDone) {
            initialRestoreDone = true;
            if (restored && !text.isEmpty()) {
                if (shown.isEmpty() && !rows.isEmpty()) {
                    search.setText("");
                    rememberSearch("");
                    refresh();
                } else {
                    search.setCursorPositionEnd();
                    search.setSelectionPos(0);
                }
            }
            selectCurrentTarget();
        }
    }

    @SuppressWarnings("unchecked")
    private GuiButton addBtn(GuiButton button) {
        buttonList.add(button);
        return button;
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (search != null) {
            rememberSearch(search.getText());
        }
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if ((keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) && selected >= 0) {
            locate(shown.get(selected));
        } else if (search.textboxKeyTyped(typedChar, keyCode)) {
            refresh();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 1 && isInsideSearch(mouseX, mouseY)) {
            search.setText("");
            search.setFocused(true);
            rememberSearch("");
            refresh();
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
        search.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private boolean isInsideSearch(int mouseX, int mouseY) {
        return mouseX >= search.xPosition && mouseX < search.xPosition + search.width
                && mouseY >= search.yPosition && mouseY < search.yPosition + search.height;
    }

    private String restoredSearch() {
        World world = mc != null ? mc.theWorld : null;
        if (world == null || lastWorld.get() != world || world.provider.dimensionId != lastDimension) {
            return "";
        }
        return lastSearch;
    }

    private void rememberSearch(String text) {
        World world = mc != null ? mc.theWorld : null;
        if (world != null) {
            lastWorld = new WeakReference<>(world);
            lastDimension = world.provider.dimensionId;
            lastSearch = text.trim().isEmpty() ? "" : text;
        } else {
            lastWorld = new WeakReference<>(null);
            lastDimension = Integer.MIN_VALUE;
            lastSearch = "";
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == LOCATE && selected >= 0) {
            locate(shown.get(selected));
        } else if (button.id == TELEPORT) {
            if (selected >= 0 && !isUnvisitedCurrent()) {
                RetroBiomeCompass.NETWORK.sendToServer(new MessageLocate(shown.get(selected).id, skipVisited, true));
            } else {
                RetroBiomeCompass.NETWORK.sendToServer(new MessageTeleport());
            }
            mc.displayGuiScreen(null);
        } else if (button.id == SORT) {
            sortByMod = !sortByMod;
            RetroBiomeCompassConfig.saveSortByMod(sortByMod);
            refresh();
        } else if (button.id == CANCEL) {
            mc.displayGuiScreen(null);
        } else if (button.id == SKIP_VISITED) {
            skipVisited = !skipVisited;
            if (skipVisitedButton != null) {
                skipVisitedButton.displayString = skipVisitedLabel();
            }
            RetroBiomeCompass.NETWORK.sendToServer(new MessageSetOptions(skipVisited));
            updateButtons();
        } else if (button.id == CLEAR_HISTORY) {
            Row chosen = selected >= 0 && selected < shown.size() ? shown.get(selected) : null;
            if (!isShiftKeyDown() && chosen != null) {
                if (chosen.visitedCount > 0) {
                    RetroBiomeCompass.NETWORK.sendToServer(new MessageClearHistory(chosen.id));
                }
            } else if (totalVisited > 0) {
                RetroBiomeCompass.NETWORK.sendToServer(new MessageClearHistory(""));
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        hoveredDetail = null;
        if (clearHistoryButton != null) {
            updateClearHistoryButton();
        }
        list.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRendererObj, I18n.format(Tags.MOD_ID + ".gui.title"), width / 2, 8, 0xFFFFFF);
        search.drawTextBox();
        if (search.getText().isEmpty() && !search.isFocused()) {
            drawString(fontRendererObj, I18n.format(Tags.MOD_ID + ".gui.search"), width / 2 - 146, 27, 0x808080);
        }
        if (shown.isEmpty()) {
            String key = rows.isEmpty() ? ".gui.empty" : ".gui.no_match";
            drawCenteredString(fontRendererObj, I18n.format(Tags.MOD_ID + key), width / 2, height / 2 - 4, 0xA0A0A0);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (skipVisitedButton != null && skipVisitedButton.func_146115_a()) {
            String description = I18n.format(Tags.MOD_ID + ".gui.skip_visited.desc");
            drawHoveringText(fontRendererObj.listFormattedStringToWidth(description, 200), mouseX, mouseY, fontRendererObj);
        } else if (clearHistoryButton != null && clearHistoryButton.func_146115_a()) {
            String description = I18n.format(Tags.MOD_ID + ".gui.clear_history.desc");
            drawHoveringText(fontRendererObj.listFormattedStringToWidth(description, 200), mouseX, mouseY, fontRendererObj);
        } else if (hoveredDetail != null) {
            drawHoveringText(fontRendererObj.listFormattedStringToWidth(hoveredDetail, 200), mouseX, mouseY, fontRendererObj);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void refresh() {
        Row previous = selected >= 0 && selected < shown.size() ? shown.get(selected) : null;
        String filter = search.getText().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Row row : rows) {
            if (filter.isEmpty() || row.name.toLowerCase(Locale.ROOT).contains(filter) || row.ownName.toLowerCase(Locale.ROOT).contains(filter)
                    || row.id.toLowerCase(Locale.ROOT).contains(filter) || row.modName.toLowerCase(Locale.ROOT).contains(filter)) {
                shown.add(row);
            }
        }
        Comparator<Row> byName = Comparator.comparing((Row row) -> row.name, String.CASE_INSENSITIVE_ORDER);
        shown.sort(sortByMod ? Comparator.comparing((Row row) -> row.modName, String.CASE_INSENSITIVE_ORDER).thenComparing(byName) : byName);
        selected = shown.indexOf(previous);
        sortButton.displayString = I18n.format(Tags.MOD_ID + (sortByMod ? ".gui.sort.mod" : ".gui.sort.name"));
        updateButtons();
    }

    private void selectCurrentTarget() {
        CompassTarget target = CompassTarget.read(mc.thePlayer.getHeldItem());
        if (target == null || target.getDimension() != mc.thePlayer.worldObj.provider.dimensionId) {
            return;
        }
        String currentId = BiomeHistoryData.normalize(target.getBiome());
        for (int i = 0; i < shown.size(); i++) {
            if (BiomeHistoryData.normalize(shown.get(i).id).equals(currentId)) {
                selected = i;
                list.scrollBy(i * list.getSlotHeight());
                updateButtons();
                return;
            }
        }
    }

    private void updateButtons() {
        locateButton.enabled = selected >= 0;
        locateButton.displayString = I18n.format(Tags.MOD_ID + (isAdvancingCurrent() ? ".gui.next" : ".gui.locate"));
        if (teleportButton != null) {
            teleportButton.enabled = selected >= 0 || hasTargetHere();
        }
        if (clearHistoryButton != null) {
            updateClearHistoryButton();
        }
    }

    private void updateClearHistoryButton() {
        Row chosen = selected >= 0 && selected < shown.size() ? shown.get(selected) : null;
        if (!isShiftKeyDown() && chosen != null) {
            clearHistoryButton.displayString = I18n.format(Tags.MOD_ID + ".gui.clear_biome", chosen.visitedCount);
            clearHistoryButton.enabled = chosen.visitedCount > 0;
        } else {
            clearHistoryButton.displayString = I18n.format(Tags.MOD_ID + ".gui.clear_all", totalVisited);
            clearHistoryButton.enabled = totalVisited > 0;
        }
    }

    private boolean isAdvancingCurrent() {
        if (!historyEnabled || !skipVisited || selected < 0 || selected >= shown.size()) {
            return false;
        }
        CompassTarget target = CompassTarget.read(mc.thePlayer.getHeldItem());
        return target != null && target.getPosition() != null
                && target.getDimension() == mc.thePlayer.worldObj.provider.dimensionId
                && BiomeHistoryData.normalize(target.getBiome()).equals(BiomeHistoryData.normalize(shown.get(selected).id));
    }

    private boolean isUnvisitedCurrent() {
        if (selected < 0 || selected >= shown.size()) {
            return false;
        }
        CompassTarget target = CompassTarget.read(mc.thePlayer.getHeldItem());
        return target != null && target.getPosition() != null && !target.isVisited()
                && target.getDimension() == mc.thePlayer.worldObj.provider.dimensionId
                && BiomeHistoryData.normalize(target.getBiome()).equals(BiomeHistoryData.normalize(shown.get(selected).id));
    }

    private boolean hasTargetHere() {
        CompassTarget target = CompassTarget.read(mc.thePlayer.getHeldItem());
        return target != null && target.getPosition() != null && target.getDimension() == mc.thePlayer.worldObj.provider.dimensionId;
    }

    private String skipVisitedLabel() {
        return I18n.format(Tags.MOD_ID + (skipVisited ? ".gui.skip_visited.on" : ".gui.skip_visited.off"));
    }

    private void locate(Row row) {
        RetroBiomeCompass.NETWORK.sendToServer(new MessageLocate(row.id, skipVisited, false));
        mc.displayGuiScreen(null);
    }

    private static final class Row {

        final String id;
        final String name;
        final String ownName;
        final String modName;
        final String climate;
        final BiomeStatus status;
        final int visitedCount;

        Row(MessageOpenCompass.Entry entry) {
            id = entry.getId();
            status = entry.getStatus();
            visitedCount = entry.getVisitedCount();
            name = ClientBiomeNames.displayName(id);
            ownName = BiomeNames.ownName(id);
            String namespace = BiomeNames.namespace(id);
            ModContainer mod = Loader.instance().getIndexedModList().get(namespace);
            modName = mod != null ? mod.getName() : namespace;
            climate = climateOf(BiomeLocator.findById(id));
        }

        private static String climateOf(@Nullable BiomeGenBase biome) {
            if (biome == null) {
                return "";
            }
            String temperature = I18n.format(Tags.MOD_ID + ".gui.climate." + biome.getTempCategory().name().toLowerCase(Locale.ROOT));
            String precipitation = I18n.format(Tags.MOD_ID + (biome.getEnableSnow() ? ".gui.snow" : biome.canSpawnLightningBolt() ? ".gui.rain" : ".gui.dry"));
            return temperature + " · " + precipitation;
        }

    }

    private class RowList extends GuiSlot {

        RowList(Minecraft minecraft, int width, int height, int top, int bottom, int slotHeight) {
            super(minecraft, width, height, top, bottom, slotHeight);
        }

        @Override
        protected int getSize() {
            return shown.size();
        }

        @Override
        protected void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY) {
            selected = slotIndex;
            updateButtons();
            if (isDoubleClick) {
                locate(shown.get(slotIndex));
            }
        }

        @Override
        protected boolean isSelected(int slotIndex) {
            return slotIndex == selected;
        }

        @Override
        protected void drawBackground() {
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - bottom * scale, mc.displayWidth, (bottom - top) * scale);
            super.drawScreen(mouseX, mouseY, partialTicks);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        @Override
        protected void drawContainerBackground(Tessellator tessellator) {
        }

        @Override
        protected void drawSlot(int slotIndex, int x, int y, int height, Tessellator tessellator, int mouseX, int mouseY) {
            Row row = shown.get(slotIndex);
            fontRendererObj.drawString(row.name, x + 2, y + 1, 0xFFFFFF);
            String detail = row.modName;
            if (row.status != BiomeStatus.CONFIRMED) {
                EnumChatFormatting color = row.status == BiomeStatus.UNCONFIRMED ? EnumChatFormatting.YELLOW : EnumChatFormatting.RED;
                detail += "  " + color + I18n.format(Tags.MOD_ID + ".gui.status." + row.status.name().toLowerCase(Locale.ROOT)) + EnumChatFormatting.GRAY;
            }
            if (!row.climate.isEmpty()) {
                detail += "  " + row.climate;
            }
            if (historyEnabled && row.visitedCount > 0) {
                detail += "  " + I18n.format(Tags.MOD_ID + ".gui.visited", row.visitedCount);
            }
            int room = getListWidth() - 8;
            if (fontRendererObj.getStringWidth(detail) > room) {
                if (mouseX >= x && mouseX < x + getListWidth() && mouseY >= y && mouseY < y + height && func_148141_e(mouseY)) {
                    hoveredDetail = detail;
                }
                detail = fontRendererObj.trimStringToWidth(detail, room - fontRendererObj.getStringWidth(ELLIPSIS)) + ELLIPSIS;
            }
            fontRendererObj.drawString(detail, x + 2, y + 11, 0x909090);
            if (mc.gameSettings.advancedItemTooltips) {
                fontRendererObj.drawString(row.id, x + 2, y + 21, 0x606060);
            }
        }

        @Override
        public int getListWidth() {
            return 300;
        }

        @Override
        protected int getScrollBarX() {
            return width / 2 + 156;
        }

    }

}
