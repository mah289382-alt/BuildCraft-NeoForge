package buildcraft.lib.client.guide.entry;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.GsonHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import buildcraft.api.BCModules;
import buildcraft.api.core.BCLog;
import buildcraft.api.registry.IScriptableRegistry.OptionallyDisabled;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.client.guide.GuiGuide;
import buildcraft.lib.client.guide.GuideManager;
import buildcraft.lib.client.guide.GuidePageRegistry;
import buildcraft.lib.client.guide.data.JsonTypeTags;
import buildcraft.lib.client.guide.loader.MarkdownPageLoader;
import buildcraft.lib.client.guide.loader.XmlPageLoader;
import buildcraft.lib.client.guide.parts.GuidePart;
import buildcraft.lib.client.guide.parts.contents.PageLink;
import buildcraft.lib.client.guide.parts.contents.PageLinkItemStack;
import buildcraft.lib.gui.GuiStack;
import buildcraft.lib.gui.ISimpleDrawable;
import buildcraft.lib.misc.GuiUtil;
import buildcraft.lib.misc.ItemStackKey;
import buildcraft.lib.registry.RegistryConfig;

public class PageEntryItemStack extends PageValueType<ItemStackValueFilter> {

    public static final PageEntryItemStack INSTANCE = new PageEntryItemStack();
    private static final JsonTypeTags TAGS = new JsonTypeTags("buildcraft.guide.contents.item_stacks");

    @Override
    public Class<ItemStackValueFilter> getEntryClass() {
        return ItemStackValueFilter.class;
    }

    @Override
    protected boolean isValid(ItemStackValueFilter typed) {
        return !typed.stack().baseStack.isEmpty();
    }

    @Override
    public void iterateAllDefault(IEntryLinkConsumer consumer, ProfilerFiller prof) {

        // For now, we can always re-enable this as a last resort fix.
        boolean limitDomains = BuiltInRegistries.ITEM.keySet().size() > BCLibConfig.guideItemSearchLimit;

        Set<String> domains = new HashSet<>();
        // Always show all of minecraft's items
        domains.add("minecraft");
        // And all of BuildCraft's items as we haven't created guide entries for them yet
        for (BCModules mod : BCModules.values()) {
            domains.add(mod.getModId());
        }
        domains.addAll(GuidePageRegistry.INSTANCE.getSourceDomains());

        if (limitDomains) {
            BCLog.logger.warn(
                "[lib.guide] Limiting the domains of items to only: {} because there are {} items!", domains,
                BuiltInRegistries.ITEM.keySet().size()
            );
        }

        // Porting note: 1.12's per-item metadata variants (Item#getSubItems) no longer exist - every variant
        // (e.g. every dye colour) is now its own registered Item, already covered by this loop. So there's
        // nothing left to "sub-iterate" - each item just contributes its own single default stack.
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier regName = BuiltInRegistries.ITEM.getKey(item);
            if (limitDomains && !domains.contains(regName.getNamespace())) {
                continue;
            }
            if (!GuideManager.INSTANCE.objectsAdded.add(item)) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            prof.push("search");
            try {
                consumer.addChild(TAGS, PageLinkItemStack.create(false, stack, prof));
            } catch (RuntimeException e) {
                throw new Error(
                    "Failed to create a page link for " + regName + " " + item.getClass() + " (" + stack + ")", e
                );
            }
            prof.pop();
        }
    }

    @Override
    public OptionallyDisabled<PageLink> createLink(String to, ProfilerFiller prof) {
        OptionallyDisabled<ItemStack> stackOpt = MarkdownPageLoader.parseItemStack(to);
        if (stackOpt.isPresent()) {
            return new OptionallyDisabled<>(PageLinkItemStack.create(true, stackOpt.get(), prof));
        } else {
            return new OptionallyDisabled<>(stackOpt.getDisabledReason());
        }
    }

    @Override
    public OptionallyDisabled<PageEntry<ItemStackValueFilter>> deserialize(Identifier name, JsonObject json,
        JsonDeserializationContext ctx) {
        JsonElement jStack = json.get("stack");
        if (jStack == null) {
            throw new JsonSyntaxException(
                "Expected either a string or an object for 'stack', but got nothing for " + json
            );
        }
        final ItemStack stack;
        final boolean matchMeta, matchNbt;
        if (jStack.isJsonPrimitive()) {
            String str = GsonHelper.convertToString(jStack, "stack");
            if (str.startsWith("{") && str.endsWith("}")) {
                stack = MarkdownPageLoader.loadComplexItemStack(str.substring(1, str.length() - 1));
                stack.setCount(1);
                matchMeta = true;
                matchNbt = !stack.isComponentsPatchEmpty();
            } else {
                if (str.startsWith("(") && str.endsWith(")")) {
                    str = str.substring(1, str.length() - 1);
                }
                Identifier loc = Identifier.parse(str);
                // BuiltInRegistries.ITEM is a DefaultedRegistry, so getValue(loc) never returns null - it falls
                // back to minecraft:air for unknown ids - hence the explicit containsKey check here.
                if (!BuiltInRegistries.ITEM.containsKey(loc)) {
                    if (RegistryConfig.hasItemBeenDisabled(loc)) {
                        return new OptionallyDisabled<>("The item '" + loc + "' has been disabled.");
                    }
                    throw new JsonSyntaxException("Invalid item: " + str);
                }
                Item item = BuiltInRegistries.ITEM.getValue(loc);
                stack = new ItemStack(item);
                matchMeta = false;
                matchNbt = false;
            }
        } else {
            // TODO!
            throw new AbstractMethodError("// TODO: Implement this!");
        }
        if (stack.isEmpty()) {
            throw new JsonSyntaxException("Unknown item " + jStack);
        }
        ItemStackValueFilter filter = new ItemStackValueFilter(new ItemStackKey(stack), matchMeta, matchNbt);
        return new OptionallyDisabled<>(new PageEntry<>(this, name, json, filter));
    }

    @Override
    public String getTitle(ItemStackValueFilter value) {
        return value.stack().baseStack.getDisplayName().getString();
    }

    @Override
    public List<String> getTooltip(ItemStackValueFilter value) {
        return GuiUtil.getFormattedTooltip(value.stack().baseStack);
    }

    @Override
    public boolean matches(ItemStackValueFilter entry, Object obj) {
        if (obj instanceof ItemStackValueFilter) {
            obj = ((ItemStackValueFilter) obj).stack().baseStack;
        }
        if (obj instanceof ItemStackKey) {
            obj = ((ItemStackKey) obj).baseStack;
        }
        if (obj instanceof ItemStack test) {
            ItemStack base = entry.stack().baseStack;
            if (base.isEmpty() || test.isEmpty()) {
                return false;
            }
            if (base.getItem() != test.getItem()) {
                return false;
            }
            // Porting note: entry.matchMeta no longer needs its own check - 1.12 metadata-variant items (e.g.
            // dyed wool) are each their own registered Item now, so the getItem() comparison above already
            // covers what matchMeta used to distinguish.
            if (entry.matchNbt() && !ItemStack.isSameItemSameComponents(base, test)) {
                return false;
            }
            return true;
        }
        return false;
    }

    @Override
    @Nullable
    public ISimpleDrawable createDrawable(ItemStackValueFilter value) {
        return new GuiStack(value.stack().baseStack);
    }

    @Override
    public Object getBasicValue(ItemStackValueFilter value) {
        return value.stack().baseStack.getItem();
    }

    @Override
    public void addPageEntries(ItemStackValueFilter value, GuiGuide gui, List<GuidePart> parts) {
        XmlPageLoader.appendAllCrafting(value.stack().baseStack, parts, gui, InactiveProfiler.INSTANCE);
    }
}
