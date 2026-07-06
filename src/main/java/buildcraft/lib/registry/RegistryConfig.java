/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.registry;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.transport.pipe.IItemPipe;

/**
 * Tracks which BuildCraft items and blocks have been disabled by the player via config.
 *
 * <p>Previously (Forge 1.12.2), each item/block registration call dynamically created a per-item boolean toggle in
 * the owning mod's {@code Configuration} file. NeoForge's {@code ModConfigSpec} requires the full schema declared
 * upfront, so this class now uses two list-based config entries:
 * <ul>
 *   <li>{@code disabled-items} — registry paths (e.g. {@code "quarry"}) of items to skip registering</li>
 *   <li>{@code disabled-blocks} — registry paths of blocks to skip registering</li>
 * </ul>
 * See {@code porting-notes/registry-config-changes.md} for a full description of the change.
 */
public class RegistryConfig {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.registry");

    // Populated at config-load time from the spec values below.
    private static final Set<String> disabledItems = new HashSet<>();
    private static final Set<String> disabledBlocks = new HashSet<>();

    // -------------------------------------------------------------------------
    // ModConfigSpec entries — call buildSpec() once, register with the mod.
    // -------------------------------------------------------------------------

    private static ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_ITEMS_CFG;
    private static ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_BLOCKS_CFG;
    private static ModConfigSpec SPEC;

    /** Build the {@link ModConfigSpec} for registry toggles. Call this once during mod construction,
     *  then pass the returned spec to {@code ModLoadingContext.get().registerConfig(...)}. */
    public static ModConfigSpec buildSpec() {
        if (SPEC != null) return SPEC;
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("BuildCraft item and block registry toggles.");
        DISABLED_ITEMS_CFG = builder
            .comment("Registry paths of BuildCraft items/pipes to skip registering (e.g. [\"quarry\", \"wooden_pipe\"]).")
            .defineListAllowEmpty("disabled-items", List.of(), () -> "", o -> o instanceof String);
        DISABLED_BLOCKS_CFG = builder
            .comment("Registry paths of BuildCraft blocks to skip registering (e.g. [\"quarry\"]).")
            .defineListAllowEmpty("disabled-blocks", List.of(), () -> "", o -> o instanceof String);
        SPEC = builder.build();
        return SPEC;
    }

    /** Call from your {@link net.neoforged.fml.event.config.ModConfigEvent} handler to sync config into the sets. */
    public static void onConfigLoad(ModConfigEvent event) {
        if (DISABLED_ITEMS_CFG == null || DISABLED_BLOCKS_CFG == null) return;
        disabledItems.clear();
        disabledItems.addAll((List<String>) DISABLED_ITEMS_CFG.get());
        disabledBlocks.clear();
        disabledBlocks.addAll((List<String>) DISABLED_BLOCKS_CFG.get());
        if (DEBUG) {
            BCDebugging.shouldDebugLog("lib.registry"); // re-evaluate for logging
        }
    }

    // -------------------------------------------------------------------------
    // Setup — kept for API compatibility; no-ops in the new system.
    // -------------------------------------------------------------------------

    /** No-op. Config is now centrally managed via {@link #buildSpec()}. */
    public static void setRegistryConfig(String modid, java.io.File file) {}

    /** No-op. Config is now centrally managed via {@link #buildSpec()}. */
    public static void useOtherModConfigFor(String from, String to) {}

    // -------------------------------------------------------------------------
    // Checking
    // -------------------------------------------------------------------------

    public static boolean isEnabled(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        if (key == null) return true;
        String path = key.getPath();
        boolean enabled = !disabledItems.contains(path);
        if (!enabled) setDisabled(getCategory(item), path);
        return enabled;
    }

    public static boolean isEnabled(Block block) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(block);
        if (key == null) return true;
        String path = key.getPath();
        boolean enabled = !disabledBlocks.contains(path);
        if (!enabled) setDisabled("blocks", path);
        return enabled;
    }

    public static boolean isEnabled(String category, String resourcePath, String langKey) {
        Set<String> set = category.equals("blocks") ? disabledBlocks : disabledItems;
        return !set.contains(resourcePath);
    }

    public static boolean hasItemBeenDisabled(Identifier loc) {
        return disabledItems.contains(loc.getPath());
    }

    public static boolean hasBlockBeenDisabled(Identifier loc) {
        return disabledBlocks.contains(loc.getPath());
    }

    // -------------------------------------------------------------------------
    // Internals
    // -------------------------------------------------------------------------

    private static String getCategory(Object obj) {
        if (obj instanceof IItemPipe) return "pipes";
        if (obj instanceof Block) return "blocks";
        return "items";
    }

    static void setDisabled(String category, String resourcePath) {
        if (category.equals("blocks")) {
            disabledBlocks.add(resourcePath);
        } else {
            disabledItems.add(resourcePath);
        }
    }
}
