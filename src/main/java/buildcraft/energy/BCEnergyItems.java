/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * 
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.energy;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.registry.RegistrationHelper;

/** <b>Porting note:</b> {@code RegistrationHelper.addItem} now takes a {@code (String tagId, Supplier<I> factory)}
 * pair and returns a {@link DeferredItem} holder (nullable if disabled), following the pattern in
 * {@code BCCoreItems}/{@code BCLibItems}. Callers must use {@code .get()} to obtain the live item, valid only after
 * {@code RegisterEvent} has fired. */
public class BCEnergyItems {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredItem<ItemBC_Neptune> globOil;

    public static void preInit() {
        globOil = HELPER.addItem("item.glob.oil", () -> new ItemBC_Neptune("item.glob.oil"));
    }
}
