/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui;

import java.util.function.Function;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import buildcraft.api.core.render.ISprite;

import buildcraft.lib.gui.json.BuildCraftJsonGui;
import buildcraft.lib.gui.json.InventorySlotHolder;
import buildcraft.lib.gui.ledger.LedgerHelp;
import buildcraft.lib.gui.ledger.LedgerOwnership;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.misc.GuiUtil;

/** Future rename: "GuiContainerBuildCraft" */
public abstract class GuiBC8<C extends ContainerBC_Neptune> extends AbstractContainerScreen<C> {
    public final BuildCraftGui mainGui;
    public final C container;

    /**
     * Rendering context for the current frame. Non-null only while extractContents is executing.
     * Lets helper methods (drawGradientRect, drawString, etc.) draw without needing a graphics param.
     */
    protected GuiGraphicsExtractor currentGraphics;

    public GuiBC8(C container) {
        super(container, container.player.getInventory(), Component.empty());
        this.container = container;
        this.mainGui = new BuildCraftGui(this, BuildCraftGui.createWindowedArea(this));
        standardLedgerInit();
    }

    /** @param sizeX @param sizeY Explicit GUI image size - {@code imageWidth}/{@code imageHeight} are {@code
     *            protected final} on {@link AbstractContainerScreen} in 1.21 (no more 1.12-style mutable {@code
     *            xSize}/{@code ySize} fields settable from {@code initGui}), so subclasses that aren't the default
     *            176x166 must pass their size up through here instead. */
    public GuiBC8(C container, int sizeX, int sizeY) {
        super(container, container.player.getInventory(), Component.empty(), sizeX, sizeY);
        this.container = container;
        this.mainGui = new BuildCraftGui(this, BuildCraftGui.createWindowedArea(this));
        standardLedgerInit();
    }

    public GuiBC8(C container, Function<GuiBC8<?>, BuildCraftGui> constructor) {
        super(container, container.player.getInventory(), Component.empty());
        this.container = container;
        this.mainGui = constructor.apply(this);
        standardLedgerInit();
    }

    /** <b>Porting note:</b> {@code imageWidth}/{@code imageHeight} are {@code final} on {@code
     * AbstractContainerScreen} in 1.21+ (no more 1.12.2-style mutable {@code xSize}/{@code ySize} that could be
     * overwritten post-construction once {@code jsonGui.load()} revealed the real size) - so the real size has
     * to be known *before* calling {@code super(...)} instead. {@link BuildCraftJsonGui#peekSize} reads just the
     * {@code size} array out of the json a first time for exactly that, then the real {@link
     * BuildCraftJsonGui#load()} (left for the subclass to call, same as before, since it needs {@code
     * preLoad(jsonGui)} property/context bindings set up first) parses the same file again afterward for
     * everything else. */
    public GuiBC8(C container, Identifier jsonGuiDef) {
        super(container, container.player.getInventory(), Component.empty(),
            BuildCraftJsonGui.peekSize(jsonGuiDef)[0], BuildCraftJsonGui.peekSize(jsonGuiDef)[1]);
        this.container = container;
        BuildCraftJsonGui jsonGui = new BuildCraftJsonGui(this, BuildCraftGui.createWindowedArea(this), jsonGuiDef);
        jsonGui.properties.put("player.inventory", new InventorySlotHolder(container, container.player.getInventory()));
        this.mainGui = jsonGui;
        standardLedgerInit();
    }

    private void standardLedgerInit() {
        if (container instanceof ContainerBCTile<?>) {
            mainGui.shownElements.add(new LedgerOwnership(mainGui, ((ContainerBCTile<?>) container).tile, true));
        }
        if (shouldAddHelpLedger()) {
            mainGui.shownElements.add(new LedgerHelp(mainGui, false));
        }
    }

    protected boolean shouldAddHelpLedger() {
        return true;
    }

    // ---- Position/size accessors ----

    /** <b>Porting note:</b> {@code leftPos}/{@code topPos}/{@code imageWidth}/{@code imageHeight} are {@code
     * protected} fields declared on {@code AbstractContainerScreen} (a different package to this class), so
     * they're only reachable from code that's actually a subclass of it - {@link BuildCraftGui} (a sibling, not
     * a subclass) can't read them directly even though it's in the same package as this class. These wrappers
     * exist for exactly that: read by {@link BuildCraftGui#createWindowedArea}. (Renamed away from {@code
     * getGuiLeft}/{@code getGuiTop}/{@code getXSize}/{@code getYSize} since those names collide with - and would
     * accidentally {@code @Override} - {@code AbstractContainerScreen}'s own deprecated-for-removal same-named
     * methods.) */
    public int getWindowLeft() { return leftPos; }
    public int getWindowTop() { return topPos; }
    public int getWindowWidth() { return imageWidth; }
    public int getWindowHeight() { return imageHeight; }

    // ---- Drawing utilities ----

    public void drawGradientRect(IGuiArea area, int startColor, int endColor) {
        if (currentGraphics == null) return;
        currentGraphics.fillGradient((int) area.getX(), (int) area.getY(), (int) area.getEndX(), (int) area.getEndY(), startColor, endColor);
    }

    public void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor) {
        if (currentGraphics == null) return;
        currentGraphics.fillGradient(left, top, right, bottom, startColor, endColor);
    }

    public Font getFontRenderer() {
        return font;
    }

    public void drawString(Font f, String text, double x, double y, int colour) {
        drawString(f, text, x, y, colour, true);
    }

    public void drawString(Font f, String text, double x, double y, int colour, boolean shadow) {
        if (currentGraphics == null) return;
        currentGraphics.text(f, text, (int) x, (int) y, colour, shadow);
    }

    public void drawProgress(GuiRectangle rect, GuiIcon icon, double widthPercent, double heightPercent) {
        if (currentGraphics == null) return;
        double nWidth = rect.width * Math.abs(widthPercent);
        double nHeight = rect.height * Math.abs(heightPercent);
        ISprite sprite = GuiUtil.subRelative(icon.sprite, 0, 0, widthPercent, heightPercent);
        double x = rect.x + mainGui.rootElement.getX();
        double y = rect.y + mainGui.rootElement.getY();
        GuiIcon.draw(currentGraphics, sprite, x, y, x + nWidth, y + nHeight);
    }

    // ---- Rendering ----

    /**
     * Main render hook. Draws background, then slots (via super), then foreground.
     * currentGraphics is valid for the duration of this call so helper draw methods work.
     */
    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        this.currentGraphics = graphics;
        try {
            mainGui.drawBackgroundLayer(graphics, a, mouseX, mouseY, () -> {});
            drawBackgroundLayer(graphics, a);
            mainGui.drawElementBackgrounds(graphics);

            super.extractContents(graphics, mouseX, mouseY, a);

            mainGui.preDrawForeground();
            drawForegroundLayer(graphics);
            mainGui.drawElementForegrounds(graphics, () -> {});
            drawForegroundLayerAboveElements(graphics);
            mainGui.postDrawForeground();
        } finally {
            this.currentGraphics = null;
        }
    }

    // ---- Tick ----

    @Override
    protected void containerTick() {
        super.containerTick();
        mainGui.tick();
    }

    // ---- Mouse ----

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        mainGui.onMouseClicked((int) event.x(), (int) event.y(), event.button());
        return handled;
    }

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        boolean handled = super.mouseDragged(event, dx, dy);
        // timeSinceLastClick is not available from MouseButtonEvent; 0 is acceptable
        mainGui.onMouseDragged((int) event.x(), (int) event.y(), event.button(), 0L);
        return handled;
    }

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean handled = super.mouseReleased(event);
        mainGui.onMouseReleased((int) event.x(), (int) event.y(), event.button());
        return handled;
    }

    // ---- Keyboard ----

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (mainGui.onKeyTyped((char) 0, event.key())) return true;
        return super.keyPressed(event);
    }

    // ---- Virtual methods for subclasses ----

    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {}

    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {}

    /** Like {@link #drawForegroundLayer(GuiGraphicsExtractor)}, but called after all IGuiElements have been drawn. */
    @SuppressWarnings("unused")
    protected void drawForegroundLayerAboveElements(GuiGraphicsExtractor graphics) {}
}
