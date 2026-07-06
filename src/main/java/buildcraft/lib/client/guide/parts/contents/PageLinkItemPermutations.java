package buildcraft.lib.client.guide.parts.contents;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.core.NonNullList;

import buildcraft.lib.client.guide.PageLine;
import buildcraft.lib.client.guide.entry.ItemStackValueFilter;
import buildcraft.lib.client.guide.entry.PageEntryItemStack;
import buildcraft.lib.client.guide.entry.PageValue;
import buildcraft.lib.client.guide.parts.GuidePage;
import buildcraft.lib.client.guide.parts.GuidePageFactory;
import buildcraft.lib.client.guide.parts.GuidePart;
import buildcraft.lib.misc.ItemStackKey;

/** Like {@link PageLinkItemStack} but contains hundreds of different permutations of different items. */
public final class PageLinkItemPermutations extends PageLink {

    private final List<ItemStack> permutations;

    private PageLinkItemPermutations(PageLine text, boolean startVisible, List<ItemStack> permutations) {
        super(text, startVisible);
        this.permutations = permutations;
    }

    @Override
    public GuidePageFactory getFactoryLink() {
        return gui -> {
            List<GuidePart> parts = new ArrayList<>();

            // Porting note: ProfilerFiller is an interface now (no instantiable concrete class, no
            // profilingEnabled field) - this is just a throwaway profiler for building child page parts, not
            // measuring anything for real, so the no-op InactiveProfiler is the right substitute.
            ProfilerFiller prof = InactiveProfiler.INSTANCE;
            for (ItemStack stack : permutations) {
                parts.add(PageLinkItemStack.create(true, stack, prof).createGuidePart(gui));
            }

            ItemStackValueFilter filter = new ItemStackValueFilter(new ItemStackKey(permutations.getFirst()), false, false);
            return new GuidePage(gui, parts, new PageValue<>(PageEntryItemStack.INSTANCE, filter));
        };
    }

    public static PageLinkItemPermutations create(boolean startVisible, NonNullList<ItemStack> stacks, ProfilerFiller prof) {
        PageLinkItemStack link = PageLinkItemStack.create(startVisible, stacks.getFirst(), prof);
        return new PageLinkItemPermutations(link.text, startVisible, stacks);
    }
}
