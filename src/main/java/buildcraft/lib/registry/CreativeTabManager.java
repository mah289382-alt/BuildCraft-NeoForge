/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.registry;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.lib.item.ICreativeSubItems;
import buildcraft.lib.registry.TagManager.EnumTagType;
import buildcraft.lib.registry.TagManager.TagEntry;

/**
 * Manages BuildCraft creative tabs.
 *
 * <p>Previously (Forge 1.12.2), each item called {@code item.setCreativeTab(CreativeTabManager.getTab(name))} during
 * registration. In NeoForge/MC 1.21+, {@code setCreativeTab()} no longer exists on {@code Item}. Items are placed in
 * tabs via {@code BuildCreativeModeTabContentsEvent} on the mod bus, or via the tab's {@code displayItems} callback.
 *
 * <p>This class now:
 * <ul>
 *   <li>Owns a {@link DeferredRegister} for BuildCraft-specific custom tabs.</li>
 *   <li>Maps "vanilla.xxx" names to {@link ResourceKey} references for vanilla tabs.</li>
 *   <li>Exposes {@link #getTabKey(String)} so event handlers can look up which tab a named entry belongs to.</li>
 * </ul>
 *
 * <p>Call {@link #register(IEventBus)} once in the main mod constructor to wire up the DeferredRegister.
 */
public class CreativeTabManager {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "buildcraft");

    /** Maps BuildCraft tab name (e.g. "buildcraft.core") → ResourceKey for event-bus lookup. */
    private static final Map<String, ResourceKey<CreativeModeTab>> tabKeys = new ConcurrentHashMap<>();

    /** Maps BuildCraft tab name → the DeferredHolder so the tab object can be retrieved after registration. */
    private static final Map<String, DeferredHolder<CreativeModeTab, CreativeModeTab>> tabHolders = new ConcurrentHashMap<>();

    /** Maps BuildCraft tab name → current icon supplier (mutable so {@link #setItem} works). */
    private static final Map<String, Supplier<ItemStack>> tabIcons = new ConcurrentHashMap<>();

    // -------------------------------------------------------------------------
    // Vanilla tab aliases — "vanilla.xxx" strings used in TagManager entries
    // -------------------------------------------------------------------------
    private static final Map<String, ResourceKey<CreativeModeTab>> VANILLA_ALIASES = new ConcurrentHashMap<>();
    static {
        // Forge 1.12.2 tab        → closest modern equivalent
        VANILLA_ALIASES.put("misc",       key("tools_and_utilities")); // old MISC → tools & utilities
        VANILLA_ALIASES.put("materials",  key("ingredients"));          // old MATERIALS → ingredients
        VANILLA_ALIASES.put("decorations",key("functional_blocks"));
        VANILLA_ALIASES.put("redstone",   key("redstone_blocks"));
        VANILLA_ALIASES.put("building_blocks", key("building_blocks"));
        VANILLA_ALIASES.put("tools",      key("tools_and_utilities"));
        VANILLA_ALIASES.put("combat",     key("combat"));
        VANILLA_ALIASES.put("food",       key("food_and_drinks"));
    }

    private static ResourceKey<CreativeModeTab> key(String vanillaPath) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(vanillaPath));
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /** Wire up the internal {@link DeferredRegister} to the mod event bus. Call once in the mod constructor. */
    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    /**
     * Get the {@link ResourceKey} for the named tab. Used by {@code BuildCreativeModeTabContentsEvent} handlers to
     * decide which items to add.
     *
     * @param name Tab name as stored in {@link TagManager} — either {@code "vanilla.misc"} style or a custom BC name.
     * @return The {@link ResourceKey}, or {@code null} if unknown.
     */
    public static ResourceKey<CreativeModeTab> getTabKey(String name) {
        if (name.startsWith("vanilla.")) {
            String after = name.substring("vanilla.".length());
            return VANILLA_ALIASES.get(after);
        }
        return tabKeys.get(name);
    }

    /**
     * Create (or retrieve) a BuildCraft custom creative tab with the given name. Safe to call multiple times;
     * returns the same tab on subsequent calls.
     */
    public static ResourceKey<CreativeModeTab> createTab(String name) {
        if (tabKeys.containsKey(name)) {
            return tabKeys.get(name);
        }
        // Mutable icon ref so setItem() can update it after the tab is created.
        Supplier<ItemStack>[] iconRef = new Supplier[1];
        iconRef[0] = () -> new ItemStack(Items.WRITABLE_BOOK); // placeholder until setItem() is called
        tabIcons.put(name, () -> iconRef[0].get());

        DeferredHolder<CreativeModeTab, CreativeModeTab> holder = TABS.register(name, () ->
            CreativeModeTab.builder()
                .title(Component.translatable("buildcraft.tab." + name))
                .icon(() -> tabIcons.get(name).get())
                // Items are populated via BuildCreativeModeTabContentsEvent — not declared here.
                .displayItems((params, output) -> {})
                .build()
        );
        tabHolders.put(name, holder);
        ResourceKey<CreativeModeTab> rk = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath("buildcraft", name));
        tabKeys.put(name, rk);
        return rk;
    }

    /** Update the icon item for a named tab.
     *
     * <p><b>Porting note:</b> {@code new ItemStack(item)}'s constructor touches {@code Holder#components()},
     * which throws "Components not bound yet" unless component binding for the item registry has already
     * completed - this isn't guaranteed by the time {@code FMLCommonSetupEvent} handlers run (they dispatch in
     * parallel across mods, and can race component binding - see {@code BuildCraftObjectCaches}'s own porting
     * note for the same underlying gap, hit earlier in this port for fluid/item caches). The stack is therefore
     * built lazily here too, not just copied lazily. */
    public static void setItem(String name, Item item) {
        if (item != null) {
            tabIcons.put(name, () -> new ItemStack(item));
        }
    }

    /** Update the icon item for a named tab.
     *
     * <p><b>Porting note:</b> takes a {@code Supplier<ItemStack>} rather than a plain {@code ItemStack} -
     * unlike {@link #setItem}, callers often build the stack via something like {@code
     * item.createItemStack(...)}, which (like {@code new ItemStack(...)}) touches {@code Holder#components()}
     * and is subject to the exact same "Components not bound yet" race as {@link #setItem} - the caller's own
     * construction needs to be deferred too, not just the copy stored here. */
    public static void setItemStack(String name, Supplier<ItemStack> stackSupplier) {
        tabIcons.put(name, () -> {
            ItemStack stack = stackSupplier.get();
            return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        });
    }

    /** Returns the live {@link CreativeModeTab} instance for a custom tab, or {@code null} if not yet registered
     *  or not a custom tab. */
    public static CreativeModeTab getTabInstance(String name) {
        DeferredHolder<CreativeModeTab, CreativeModeTab> holder = tabHolders.get(name);
        return holder != null ? holder.get() : null;
    }

    /** Porting note: this is the actual handler that makes every {@code .tab(...)} assignment from {@link
     * TagManager} (and {@link #createTab}'s custom tabs) do something - previously, every module called {@code
     * TagEntry#tab(...)}/{@code createTab(...)}, and every comment in this codebase referencing {@code
     * BuildCreativeModeTabContentsEvent} assumed a handler for it existed somewhere - but none was ever written,
     * so every BuildCraft item silently never appeared in any creative tab (custom or vanilla) at all. Registered
     * from {@code BCLib}'s constructor via {@code modBus.addListener(CreativeTabManager::onBuildContents)} (a
     * mod-bus event, confirmed via its own {@code IModBusEvent} interface - unlike most events used elsewhere in
     * this port, which are on {@code NeoForge.EVENT_BUS}).
     *
     * <p>Fires once per existing creative tab (vanilla and modded); for each {@link TagManager.TagEntry} with
     * both a registry name and a tab assignment, resolves the live {@link Item} and checks whether its assigned
     * tab matches the one currently being built. */
    public static void onBuildContents(BuildCreativeModeTabContentsEvent event) {
        ResourceKey<CreativeModeTab> targetTab = event.getTabKey();
        for (TagEntry entry : TagManager.getAllTags()) {
            if (!entry.id.startsWith("item.")) {
                continue;
            }
            if (!entry.hasSingleTag(EnumTagType.REGISTRY_NAME) || !entry.hasSingleTag(EnumTagType.CREATIVE_TAB)) {
                continue;
            }
            ResourceKey<CreativeModeTab> entryTab = getTabKey(entry.getSingleTag(EnumTagType.CREATIVE_TAB));
            if (entryTab == null || !entryTab.equals(targetTab)) {
                continue;
            }
            Identifier loc = Identifier.fromNamespaceAndPath("buildcraft", entry.getSingleTag(EnumTagType.REGISTRY_NAME));
            if (!BuiltInRegistries.ITEM.containsKey(loc)) {
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(loc);
            if (item != null && item != Items.AIR) {
                // Multi-variant items (e.g. the engine's five types) expand to one entry per variant -
                // the modern replacement for 1.12's meta-based getSubItems expansion.
                if (item instanceof ICreativeSubItems subItems) {
                    java.util.List<ItemStack> stacks = new java.util.ArrayList<>();
                    subItems.addCreativeSubItems(stacks);
                    for (ItemStack stack : stacks) {
                        if (!stack.isEmpty()) {
                            event.accept(stack);
                        }
                    }
                } else {
                    event.accept(item);
                }
            }
        }
    }
}
