/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.Identifier;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.tile.item.ItemHandlerSimple;

import buildcraft.transport.container.ContainerDiamondPipe;

public class GuiDiamondPipe extends GuiBC8<ContainerDiamondPipe> {
    private static final Identifier TEXTURE = Identifier.parse("buildcrafttransport:textures/gui/filter.png");
    private static final Identifier TEXTURE_CB = Identifier.parse("buildcrafttransport:textures/gui/filter_cb.png");
    private static final int SIZE_X = 175, SIZE_Y = 225;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE, 0, 0, SIZE_X, SIZE_Y);
    private static final GuiIcon ICON_GUI_CB = new GuiIcon(TEXTURE_CB, 0, 0, SIZE_X, SIZE_Y);

    Inventory playerInventory;
    ItemHandlerSimple filterInventory;

    /** <b>Porting note:</b> used to take {@code (Player, PipeBehaviourDiamond)} and construct its own {@code
     * ContainerDiamondPipe} internally - switched to the standard {@code (container)} constructor shape required
     * by {@code MenuScreens.register} (see {@code BCTransportMenus}/{@code BCTransportGuis}). */
    public GuiDiamondPipe(ContainerDiamondPipe container) {
        super(container, SIZE_X, SIZE_Y);
        this.playerInventory = container.player.getInventory();
        this.filterInventory = container.getFilterInventory();
    }

    @Override
    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {
        String string = LocaleUtil.localize("gui.pipes.emerald.title");
        double titleX = mainGui.rootElement.getX() + 8;
        double titleY = mainGui.rootElement.getY() + 6;
        graphics.text(font, string, (int) titleX, (int) titleY, 0x404040);

        double invY = mainGui.rootElement.getY() + imageHeight - 97;
        graphics.text(font, LocaleUtil.localize("gui.inventory"), (int) titleX, (int) invY, 0x404040);
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        if (BCLibConfig.colourBlindMode) {
            ICON_GUI_CB.drawAt(graphics, mainGui.rootElement);
        } else {
            ICON_GUI.drawAt(graphics, mainGui.rootElement);
        }
    }
}
