/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.parts;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;

import com.google.common.collect.ImmutableList;

import net.minecraft.world.item.ItemStack;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;

import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.entry.ItemStackValueFilter;
import buildcraft.lib.client.guide.entry.PageEntryItemStack;
import buildcraft.lib.client.guide.entry.PageValue;
import buildcraft.lib.client.guide.loader.XmlPageLoader;

@Deprecated
public class GuidePageStandInRecipes extends GuidePage {
    public GuidePageStandInRecipes(GuiGuide gui, List<GuidePart> parts, ItemStack stack) {
        super(gui, parts, new PageValue<>(PageEntryItemStack.INSTANCE, new ItemStackValueFilter(stack)));
    }

    // This class is itself @Deprecated (a stand-in pending GuidePage/GuidePageEntry being merged - see
    // GuideManager's own note on its call to this), so its own constructor calls below trip the same warning.
    @SuppressWarnings("deprecation")
    @Nonnull
    public static GuidePageFactory createFactory(@Nonnull ItemStack stack) {
        // Porting note: ProfilerFiller is an interface now (no instantiable concrete class) - this is just a
        // throwaway profiler for building stand-in recipe pages, not measuring anything for real, so the no-op
        // InactiveProfiler is the right substitute.
        List<GuidePartFactory> factories = XmlPageLoader.loadAllCrafting(stack, InactiveProfiler.INSTANCE, 0);
        if (factories.isEmpty()) {
            return gui -> new GuidePageStandInRecipes(gui, ImmutableList.of(new GuideText(gui, "No recipes!")), stack);
        }
        return (gui) -> {
            List<GuidePart> parts = new ArrayList<>();
            for (GuidePartFactory factory : factories) {
                parts.add(factory.createNew(gui));
            }
            return new GuidePageStandInRecipes(gui, parts, stack);
        };
    }

    @Override
    public boolean shouldPersistHistory() {
        return false;
    }

    @Override
    public GuidePageBase createReloaded() {
        // Recipes won't have reloaded, so there's no need to change what is displayed.
        return this;
    }
}
