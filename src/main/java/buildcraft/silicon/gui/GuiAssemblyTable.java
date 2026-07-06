/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.silicon.gui;

import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;
import buildcraft.lib.gui.pos.PositionAbsolute;

import buildcraft.silicon.EnumAssemblyRecipeState;
import buildcraft.silicon.container.ContainerAssemblyTable;
import buildcraft.silicon.tile.TileAssemblyTable;

public class GuiAssemblyTable extends GuiBC8<ContainerAssemblyTable> {
    private static final Identifier TEXTURE_BASE = Identifier.parse("buildcraftsilicon:textures/gui/assembly_table.png");
    private static final int SIZE_X = 176, SIZE_Y = 220;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);
    private static final GuiIcon ICON_SAVED = new GuiIcon(TEXTURE_BASE, SIZE_X, 0, 16, 16);
    private static final GuiIcon ICON_SAVED_ENOUGH = new GuiIcon(TEXTURE_BASE, SIZE_X, 16, 16, 16);
    private static final GuiIcon ICON_SAVED_ENOUGH_ACTIVE = new GuiIcon(TEXTURE_BASE, SIZE_X, 32, 16, 16);
    private static final GuiIcon ICON_PROGRESS = new GuiIcon(TEXTURE_BASE, SIZE_X, 48, 4, 70);
    private static final GuiRectangle RECT_PROGRESS = new GuiRectangle(86, 36, 4, 70);

    public GuiAssemblyTable(ContainerAssemblyTable container) {
        super(container, SIZE_X, SIZE_Y);
        mainGui.shownElements.add(new LedgerTablePower(mainGui, container.tile, true));
    }

    private IGuiPosition getPos(int index) {
        int posX = index % 3;
        int posY = index / 3;
        return new PositionAbsolute(116 + posX * 18, 36 + posY * 18);
    }

    private IGuiArea getArea(int index) {
        return index < 3 * 4
                ? new GuiRectangle(16, 16).offset(mainGui.rootElement).offset(getPos(index))
                : GuiRectangle.ZERO;
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        ICON_GUI.drawAt(graphics, mainGui.rootElement);

        long target = container.tile.getTarget();
        if (target != 0) {
            double v = (double) container.tile.power / target;
            ICON_PROGRESS.drawCutInside(
                    graphics,
                    new GuiRectangle(
                            RECT_PROGRESS.x,
                            (int) (RECT_PROGRESS.y + RECT_PROGRESS.height * Math.max(1 - v, 0)),
                            RECT_PROGRESS.width,
                            (int) Math.ceil(RECT_PROGRESS.height * Math.min(v, 1))
                    ).offset(mainGui.rootElement)
            );
        }
        int i = 0;
        for (EnumAssemblyRecipeState state : container.tile.recipesStates.values()) {
            if (state == EnumAssemblyRecipeState.SAVED) {
                ICON_SAVED.drawAt(graphics, getArea(i));
            }
            if (state == EnumAssemblyRecipeState.SAVED_ENOUGH) {
                ICON_SAVED_ENOUGH.drawAt(graphics, getArea(i));
            }
            if (state == EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE) {
                ICON_SAVED_ENOUGH_ACTIVE.drawAt(graphics, getArea(i));
            }
            i++;
        }
    }

    @Override
    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {
        // Porting note: I18n#format(String) was renamed to get(String, Object...).
        String title = I18n.get("tile.assemblyTableBlock.name");
        graphics.text(font, title, leftPos + (imageWidth - font.width(title)) / 2, topPos + 15, 0x404040);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (event.button() == 0) {
            int i = 0;
            for (Map.Entry<TileAssemblyTable.AssemblyInstruction, EnumAssemblyRecipeState> entry
                : container.tile.recipesStates.entrySet()) {
                if (getArea(i).contains(event.x(), event.y())) {
                    container.tile.sendRecipeStateToServer(
                            entry.getKey(),
                            entry.getValue() == EnumAssemblyRecipeState.POSSIBLE
                                    ? EnumAssemblyRecipeState.SAVED
                                    : EnumAssemblyRecipeState.POSSIBLE
                    );
                }
                i++;
            }
        }
        return handled;
    }
}
