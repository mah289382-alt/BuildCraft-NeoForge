/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;

import buildcraft.builders.BCBuildersItems;
import buildcraft.builders.container.ContainerReplacer;
import buildcraft.builders.snapshot.ClientSnapshots;

public class GuiReplacer extends GuiBC8<ContainerReplacer> {
    private static final Identifier TEXTURE_BASE = Identifier.parse("buildcraftbuilders:textures/gui/replacer.png");
    private static final int SIZE_X = 176, SIZE_Y = 241;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);

    private EditBox nameField;

    public GuiReplacer(ContainerReplacer container) {
        super(container, SIZE_X, SIZE_Y);
    }

    @Override
    public void init() {
        super.init();
        nameField = new EditBox(font, leftPos + 30, topPos + 117, 138, 12, Component.empty());
        addRenderableWidget(nameField);
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        ICON_GUI.drawAt(graphics, mainGui.rootElement);
        ClientSnapshots.INSTANCE.renderSnapshot(
            graphics,
            BCBuildersItems.snapshot.get().getHeader(container.tile.invSnapshot.getStackInSlot(0)),
            leftPos + 8,
            topPos + 9,
            160,
            100
        );
    }
}
