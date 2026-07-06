/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.registry;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

/**
 * Tracks registry-name migrations for items and blocks (old name → new name).
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * The old system used {@code RegistryEvent.MissingMappings}, which no longer exists in NeoForge.
 * Modern Minecraft handles world-data migration via DataFixerUpper (DFU). To fully restore migration
 * support, each old→new item/block ID pair registered here should be implemented as a DFU schema fix.
 *
 * <p>For now: migration data is still collected via {@link #addItemMigration}/{@link #addBlockMigration}
 * so the information is preserved, but automatic remapping of old world saves is stubbed.
 *
 * <p>TODO: implement DFU-based migration using {@code Schema} + {@code References} to rename
 * old BuildCraft registry IDs in saved chunk/entity/block-entity data.
 */
public enum MigrationManager {
    INSTANCE;

    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.migrate");

    private final Map<String, Item> itemMigrations = new HashMap<>();
    private final Map<String, Block> blockMigrations = new HashMap<>();

    public void addItemMigration(Item to, String... oldNames) {
        if (to == null) return; // item was disabled — skip
        Identifier toKey = BuiltInRegistries.ITEM.getKey(to);
        for (String old : oldNames) {
            String oldLower = old.toLowerCase(Locale.ROOT);
            if (itemMigrations.containsKey(oldLower)) {
                throw new IllegalArgumentException("Already registered item migration \"" + oldLower + "\"!");
            }
            itemMigrations.put(oldLower, to);
            if (DEBUG) {
                BCLog.logger.info("[lib.migrate] Adding item migration from " + oldLower + " to " + toKey);
            }
        }
    }

    public void addBlockMigration(Block to, String... oldNames) {
        if (to == null) return; // block was disabled — skip
        Identifier toKey = BuiltInRegistries.BLOCK.getKey(to);
        for (String old : oldNames) {
            String oldLower = old.toLowerCase(Locale.ROOT);
            if (blockMigrations.containsKey(oldLower)) {
                throw new IllegalArgumentException("Already registered block migration \"" + oldLower + "\"!");
            }
            blockMigrations.put(oldLower, to);
            if (DEBUG) {
                BCLog.logger.info("[lib.migrate] Adding block migration from " + oldLower + " to " + toKey);
            }
        }
    }

    /**
     * Returns the item migrations map for use by DFU schema fixers.
     * Keys are old registry paths (lowercase, e.g. {@code "quarry"}), values are the new Item instances.
     */
    public Map<String, Item> getItemMigrations() {
        return itemMigrations;
    }

    /**
     * Returns the block migrations map for use by DFU schema fixers.
     * Keys are old registry paths (lowercase), values are the new Block instances.
     */
    public Map<String, Block> getBlockMigrations() {
        return blockMigrations;
    }

    // Old RegistryEvent.MissingMappings handlers are removed — that event no longer exists in NeoForge.
    // TODO: register DFU (DataFixerUpper) fixers here using getItemMigrations()/getBlockMigrations()
    //       to remap old registry IDs in saved world data (chunk sections, block entities, items in containers).
    //       See net.minecraft.util.datafix for the DFU schema/reference framework.
}
