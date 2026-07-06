/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.builders;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.builders.item.ItemFillerPlanner;
import buildcraft.builders.item.ItemSchematicSingle;
import buildcraft.builders.item.ItemSnapshot;

/** <b>Porting note:</b> {@code RegistrationHelper.addItem} now takes a {@code (String tagId, Supplier<I> factory)}
 * pair and returns a {@link DeferredItem} holder (nullable if disabled), following the pattern in
 * {@code BCCoreItems}/{@code BCLibItems}. Callers must use {@code .get()} to obtain the live item, valid only after
 * {@code RegisterEvent} has fired. */
public class BCBuildersItems {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredItem<ItemSnapshot> snapshot;
    public static DeferredItem<ItemSchematicSingle> schematicSingle;
    public static DeferredItem<ItemFillerPlanner> addonFillerPlanner;

    public static void fmlPreInit() {
        snapshot = HELPER.addItem("item.snapshot", () -> new ItemSnapshot("item.snapshot"));
        schematicSingle = HELPER.addItem("item.schematic.single", () -> new ItemSchematicSingle("item.schematic.single"));
        addonFillerPlanner = HELPER.addItem("item.filler_planner", () -> new ItemFillerPlanner("item.filler_planner"));
    }
}
