/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.help;

import java.util.List;

import net.minecraft.client.Minecraft;


import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.IGuiElement;
import buildcraft.lib.gui.elem.GuiElementContainerHelp;
import buildcraft.lib.gui.elem.GuiElementText;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.StringUtilBC;

/** Defines some information used when displaying help text about a specific {@link IGuiElement}. If you want to display
 * help at a particular position, but the target is not an {@link IGuiElement} then you should use
 * {@link DummyHelpElement}. */
public class ElementHelpInfo {
    public final String title;
    public final int colour;
    public final String[] localeKeys;
    public final boolean isPreTranslated;

    public ElementHelpInfo(String title, int colour, String... localeKeys) {
        this.title = title;
        this.colour = colour;
        this.localeKeys = localeKeys;
        this.isPreTranslated = false;
    }

    public ElementHelpInfo(String title, int colour, boolean isPreTranslated, String... localeKeys) {
        this.title = title;
        this.colour = colour;
        this.localeKeys = localeKeys;
        this.isPreTranslated = isPreTranslated;
    }

    public static ElementHelpInfo preTranslated(String title, int colour, String... lines) {
        return new ElementHelpInfo(title, colour, true, lines);
    }


    public final HelpPosition target(IGuiArea target) {
        return new HelpPosition(this, target);
    }

    /** {@code GuiElementContainerHelp} is marked {@code @Deprecated} by its own original author ("Help *should*
     * be moved to GuiElementContainer rather than this") - a pre-existing architectural note, not something
     * introduced by this port. Migrating the whole help-overlay system onto {@code GuiElementContainer} is a
     * much larger redesign than this porting pass covers, so it's kept as-is here, matching the same
     * "kept deliberately" precedent already used for other deprecated-but-unchanged APIs in this port. */
    @SuppressWarnings("deprecation")

    public void addGuiElements(GuiElementContainerHelp container) {
        BuildCraftGui gui = container.gui;
        int y = 20;
        for (String key : localeKeys) {
            if (key == null) {
                y += Minecraft.getInstance().font.lineHeight + 5;
                continue;
            }
            String localized = isPreTranslated ? key : LocaleUtil.localize(key);
            List<String> lines = StringUtilBC.splitIntoLines(localized);

            for (String line : lines) {
                GuiElementText elemText = new GuiElementText(gui, container.offset(0, y), line, 0);
                container.add(elemText);
                y += (int) (elemText.getHeight() + 5);
            }
        }
    }

    /** Stores an {@link ElementHelpInfo} information, as well as the target area which the help element relates to. */

    public static final class HelpPosition {
        public final ElementHelpInfo info;
        public final IGuiArea target;

        private HelpPosition(ElementHelpInfo info, IGuiArea target) {
            this.info = info;
            this.target = target;
        }
    }
}
