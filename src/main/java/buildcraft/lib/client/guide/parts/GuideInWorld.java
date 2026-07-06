/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.world.WorldState;

/** Porting note: genuinely unimplemented, not just an API-rename gap - {@code GuideInWorldFactory} (this
 * class's only intended caller) itself just {@code return}s {@code null} rather than ever constructing one,
 * and {@link WorldState}'s own {@code FakeWorld}/{@code BlueprintBase} schematic-rendering backing is commented
 * out too. Real 3D in-world schematic previews inside the 2D guide book need that whole fake-world subsystem
 * built first, so {@code fullscreen}/{@code state} are kept as real fields (whatever real implementation lands
 * here will need them) and the methods stay honest about not being implemented rather than faking a behaviour. */
public class GuideInWorld extends GuidePart {
    private final boolean fullscreen;
    private final WorldState state;

    public GuideInWorld(GuiGuide gui, boolean fullscreen, WorldState state) {
        super(gui);
        this.fullscreen = fullscreen;
        this.state = state;
    }

    @Override
    public PagePosition renderIntoArea(GuiGraphicsExtractor unusedGraphics, int unusedX, int unusedY,
        int unusedWidth, int unusedHeight, PagePosition unusedCurrent, int unusedIndex) {
        // TODO Auto-generated method stub
        throw new AbstractMethodError("Implement this!");
    }

    @Override
    public PagePosition handleMouseClick(int unusedX, int unusedY, int unusedWidth, int unusedHeight,
        PagePosition unusedCurrent, int unusedIndex, int unusedMouseX, int unusedMouseY) {
        // TODO Auto-generated method stub
        throw new AbstractMethodError("Implement this!");
    }
}
