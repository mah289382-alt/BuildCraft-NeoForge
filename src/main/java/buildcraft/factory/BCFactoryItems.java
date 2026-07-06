/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.lib.BCLib;
import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.factory.item.ItemWaterGel;

/** <b>Porting note:</b> {@code RegistrationHelper.addItem} now takes a {@code (String tagId, Supplier<I> factory)}
 * pair and returns a {@link DeferredItem} holder (nullable if disabled), following the pattern in
 * {@code BCCoreItems}/{@code BCLibItems}. Callers must use {@code .get()} to obtain the live item, valid only after
 * {@code RegisterEvent} has fired. */
public class BCFactoryItems {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredItem<ItemBC_Neptune> plasticSheet;
    public static DeferredItem<ItemWaterGel> waterGel;
    public static DeferredItem<ItemBC_Neptune> gelledWater;

    public static void fmlPreInit() {
        if (BCLib.DEV) {
            plasticSheet = HELPER.addItem("item.plastic.sheet", () -> new ItemBC_Neptune("item.plastic.sheet"));
        }
        waterGel = HELPER.addItem("item.water_gel_spawn", () -> new ItemWaterGel("item.water_gel_spawn"));
        gelledWater = HELPER.addItem("item.gel", () -> new ItemBC_Neptune("item.gel"));
    }
}
