package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.StructureNames;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.item.CompassSearchMode;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import com.cosmos.retrostructurecompass.network.MessageLocate;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import com.cosmos.retrostructurecompass.network.MessageTeleport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pick the structure the compass should point to.
 */
public class GuiStructureCompass extends GuiScreen {

    private static final int LOCATE = 0;
    private static final int TELEPORT = 1;
    private static final int SORT = 2;
    private static final int CANCEL = 3;
    private static final int MODE = 4;

    private final EnumHand hand;
    private final boolean canChooseMode;
    /**
     * The server's side of the list: what each mode does with each reliability tier
     */
    private final MessageOpenCompass server;
    private SearchMode mode;
    private final List<Row> rows = new ArrayList<>();
    private final List<Row> shown = new ArrayList<>();
    private boolean sortByMod;
    private int selected = -1;

    private GuiTextField search;
    /**
     * The second line of the row under the mouse, when it was too long to show whole
     */
    private String hoveredDetail;
    private static final String ELLIPSIS = "...";
    private RowList list;
    private GuiButton locateButton;
    @Nullable
    private GuiButton teleportButton;
    private GuiButton sortButton;
    private GuiButton modeButton;

    public GuiStructureCompass(MessageOpenCompass message) {
        hand = message.getHand();
        canChooseMode = message.canChooseMode();
        server = message;
        mode = CompassSearchMode.get(Minecraft.getMinecraft().player.getHeldItem(hand));
        sortByMod = RetroStructureCompassConfig.client.sortByMod;
        for (MessageOpenCompass.Entry entry : message.getEntries()) {
            rows.add(new Row(entry));
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        String text = search != null ? search.getText() : "";
        // The mode button, where the server lets this player choose, takes the right end of the search row
        search = new GuiTextField(0, fontRenderer, width / 2 - 150, 22, canChooseMode ? 196 : 300, 18);
        search.setText(text);
        search.setFocused(true);
        // With advanced tooltips (F3+H) each row gets a third line for the full structure id
        list = new RowList(mc, width, height, 46, height - 36, mc.gameSettings.advancedItemTooltips ? 32 : 22);
        buttonList.clear();
        locateButton = addButton(new GuiButton(LOCATE, 0, height - 28, 0, 20, I18n.format(Tags.MOD_ID + ".gui.locate")));
        // Ops only, like /tp. Goes to the selected structure, or with none selected to the one the compass already
        // points at
        teleportButton = null;
        if (ItemStructureCompass.canTeleport(mc.player)) {
            teleportButton = addButton(new GuiButton(TELEPORT, 0, height - 28, 0, 20, I18n.format(Tags.MOD_ID + ".gui.teleport")));
        }
        sortButton = addButton(new GuiButton(SORT, 0, height - 28, 0, 20, ""));
        addButton(new GuiButton(CANCEL, 0, height - 28, 0, 20, I18n.format("gui.cancel")));
        // Spread the buttons over the 308 pixels the list is wide
        int buttonWidth = (308 - 4 * (buttonList.size() - 1)) / buttonList.size();
        for (int i = 0; i < buttonList.size(); i++) {
            buttonList.get(i).x = width / 2 - 154 + i * (buttonWidth + 4);
            buttonList.get(i).width = buttonWidth;
        }
        if (canChooseMode) {
            modeButton = addButton(new GuiButton(MODE, width / 2 + 50, 21, 104, 20, modeLabel()));
        }
        refresh();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if ((keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) && selected >= 0) {
            locate(shown.get(selected));
        } else if (search.textboxKeyTyped(typedChar, keyCode)) {
            refresh();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        search.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        list.handleMouseInput();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == LOCATE && selected >= 0) {
            locate(shown.get(selected));
        } else if (button.id == TELEPORT) {
            if (selected >= 0) {
                RetroStructureCompass.NETWORK.sendToServer(new MessageLocate(hand, shown.get(selected).id, mode, true));
            } else {
                RetroStructureCompass.NETWORK.sendToServer(new MessageTeleport(hand));
            }
            mc.displayGuiScreen(null);
        } else if (button.id == SORT) {
            sortByMod = !sortByMod;
            // Kept for the next time the list opens, also after a restart
            RetroStructureCompassConfig.client.sortByMod = sortByMod;
            ConfigManager.sync(Tags.MOD_ID, Config.Type.INSTANCE);
            refresh();
        } else if (button.id == CANCEL) {
            mc.displayGuiScreen(null);
        } else if (button.id == MODE) {
            mode = CompassSearchMode.next(mode);
            modeButton.displayString = modeLabel();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // The world stays visible behind the list, dimmed like behind an inventory
        drawDefaultBackground();
        hoveredDetail = null;
        list.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRenderer, I18n.format(Tags.MOD_ID + ".gui.title"), width / 2, 8, 0xFFFFFF);
        search.drawTextBox();
        if (search.getText().isEmpty() && !search.isFocused()) {
            drawString(fontRenderer, I18n.format(Tags.MOD_ID + ".gui.search"), width / 2 - 146, 27, 0x808080);
        }
        if (shown.isEmpty()) {
            String key = rows.isEmpty() ? ".gui.empty" : ".gui.no_match";
            drawCenteredString(fontRenderer, I18n.format(Tags.MOD_ID + key), width / 2, height / 2 - 4, 0xA0A0A0);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (modeButton != null && modeButton.isMouseOver()) {
            String description = I18n.format(Tags.MOD_ID + ".gui.mode." + mode.name().toLowerCase(Locale.ROOT) + ".desc");
            drawHoveringText(fontRenderer.listFormattedStringToWidth(description, 200), mouseX, mouseY);
        } else if (hoveredDetail != null) {
            drawHoveringText(fontRenderer.listFormattedStringToWidth(hoveredDetail, 200), mouseX, mouseY);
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
            if (filter.isEmpty() || row.name.toLowerCase(Locale.ROOT).contains(filter) || row.derivedName.toLowerCase(Locale.ROOT).contains(filter)
                    || row.id.toLowerCase(Locale.ROOT).contains(filter)
                    || row.modName.toLowerCase(Locale.ROOT).contains(filter)) {
                shown.add(row);
            }
        }
        Comparator<Row> byName = Comparator.comparing((Row row) -> row.name, String.CASE_INSENSITIVE_ORDER);
        shown.sort(sortByMod ? Comparator.comparing((Row row) -> row.modName, String.CASE_INSENSITIVE_ORDER).thenComparing(byName) : byName);
        selected = shown.indexOf(previous);
        sortButton.displayString = I18n.format(Tags.MOD_ID + (sortByMod ? ".gui.sort.mod" : ".gui.sort.name"));
        updateButtons();
    }

    private void updateButtons() {
        locateButton.enabled = selected >= 0;
        if (teleportButton != null) {
            teleportButton.enabled = selected >= 0 || hasTargetHere();
        }
    }

    private boolean hasTargetHere() {
        CompassTarget target = CompassTarget.read(mc.player.getHeldItem(hand));
        return target != null && target.getPosition() != null && target.getDimension() == mc.player.world.provider.getDimension();
    }

    private String modeLabel() {
        return I18n.format(Tags.MOD_ID + ".gui.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    private void locate(Row row) {
        RetroStructureCompass.NETWORK.sendToServer(new MessageLocate(hand, row.id, mode, false));
        mc.displayGuiScreen(null);
    }

    private static final class Row {

        final String id;
        final String name;
        final String derivedName;
        final String modName;
        final boolean unexplored;
        @Nullable
        final PredictionReliability reliability;

        Row(MessageOpenCompass.Entry entry) {
            id = entry.getId();
            name = ClientStructureNames.displayName(id);
            derivedName = StructureNames.derivedName(id);
            String namespace = StructureNames.namespace(id);
            ModContainer mod = Loader.instance().getIndexedModList().get(namespace);
            modName = mod != null ? mod.getName() : namespace;
            unexplored = entry.canFindUnexplored();
            reliability = entry.getReliability();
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

        /**
         * Without the dirt bands that normally cover the rows scrolled past the list's edges, clip the list to its
         * area instead, or they would show over the search box and the buttons
         */
        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            int scale = new ScaledResolution(mc).getScaleFactor();
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - bottom * scale, mc.displayWidth, (bottom - top) * scale);
            super.drawScreen(mouseX, mouseY, partialTicks);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        /**
         * No dirt behind the rows: the world shows through
         */
        @Override
        protected void drawContainerBackground(Tessellator tessellator) {
        }

        /**
         * No dirt bands above and below the list either
         */
        @Override
        protected void overlayBackground(int startY, int endY, int startAlpha, int endAlpha) {
        }

        @Override
        protected void drawSlot(int slotIndex, int x, int y, int height, int mouseX, int mouseY, float partialTicks) {
            Row row = shown.get(slotIndex);
            fontRenderer.drawString(row.name, x + 2, y + 1, 0xFFFFFF);
            String detail = row.modName;
            if (!row.unexplored || row.reliability == null) {
                detail += "  " + I18n.format(Tags.MOD_ID + ".gui.explored_only");
            } else {
                Reliability tier = row.reliability.getReliability();
                // Players who can't choose search as the server is set up, whatever the compass remembers
                boolean onlyGenerated = server.searchModeFor(canChooseMode ? mode : SearchMode.DEFAULT, tier) == SearchMode.GENERATED;
                if (tier == Reliability.EXACT && !onlyGenerated) {
                    detail += "  " + I18n.format(Tags.MOD_ID + ".gui.exact");
                } else {
                    // The versions are in the tooltip and the HUD once it is the target
                    detail += "  " + ClientReliability.format(row.reliability, true) + TextFormatting.GRAY;
                    if (onlyGenerated) {
                        detail += "  " + I18n.format(Tags.MOD_ID + ".gui.generated_only");
                    }
                }
            }
            int room = getListWidth() - 8;
            if (fontRenderer.getStringWidth(detail) > room) {
                // Cut short with an ellipsis; the whole line shows when hovered
                if (mouseX >= x && mouseX < x + getListWidth() && mouseY >= y && mouseY < y + height && isMouseYWithinSlotBounds(mouseY)) {
                    hoveredDetail = detail;
                }
                detail = fontRenderer.trimStringToWidth(detail, room - fontRenderer.getStringWidth(ELLIPSIS)) + ELLIPSIS;
            }
            fontRenderer.drawString(detail, x + 2, y + 11, 0x909090);
            if (mc.gameSettings.advancedItemTooltips) {
                fontRenderer.drawString(row.id, x + 2, y + 21, 0x606060);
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
