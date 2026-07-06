/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.api.BCItems;

import buildcraft.lib.item.ItemPluggableSimple;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.silicon.item.ItemGateCopier;
import buildcraft.silicon.item.ItemPluggableFacade;
import buildcraft.silicon.item.ItemPluggableGate;
import buildcraft.silicon.item.ItemPluggableLens;
import buildcraft.silicon.item.ItemRedstoneChipset;
import buildcraft.silicon.plug.PluggablePulsar;

/** <b>Porting note:</b> {@code RegistrationHelper.addItem} now takes a {@code (String tagId, Supplier<I> factory)}
 * pair and returns a {@link DeferredItem} holder (nullable if disabled), following the pattern in
 * {@code BCCoreItems}/{@code BCLibItems}. Callers must use {@code .get()} to obtain the live item, valid only after
 * {@code RegisterEvent} has fired. The {@code FacadeAPI.facadeItem = plugFacade} wiring previously done here must
 * move to a post-registration hook (e.g. {@code FMLCommonSetupEvent}), same as {@code FluidItemDrops.item} in
 * {@code BCCoreItems}. */
public class BCSiliconItems {
    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredItem<ItemRedstoneChipset> redstoneChipset;
    public static DeferredItem<ItemGateCopier> gateCopier;

    public static DeferredItem<ItemPluggableGate> plugGate;
    public static DeferredItem<ItemPluggableLens> plugLens;
    public static DeferredItem<ItemPluggableSimple> plugPulsar;
    public static DeferredItem<ItemPluggableSimple> plugLightSensor;
    public static DeferredItem<ItemPluggableSimple> plugTimer;
    public static DeferredItem<ItemPluggableFacade> plugFacade;

    public static void preInit() {
        redstoneChipset = HELPER.addItem("item.redstone_chipset", () -> new ItemRedstoneChipset("item.redstone_chipset"));
        gateCopier = HELPER.addItem("item.gate_copier", () -> new ItemGateCopier("item.gate_copier"));

        plugGate = HELPER.addItem("item.plug.gate", () -> new ItemPluggableGate("item.plug.gate"));
        plugLens = HELPER.addItem("item.plug.lens", () -> new ItemPluggableLens("item.plug.lens"));
        plugPulsar = HELPER.addItem("item.plug.pulsar", () -> new ItemPluggableSimple("item.plug.pulsar", BCSiliconPlugs.pulsar,
            PluggablePulsar::new, ItemPluggableSimple.PIPE_BEHAVIOUR_ACCEPTS_RS_POWER));
        plugLightSensor = HELPER.addItem("item.plug.light_sensor", () -> new ItemPluggableSimple("item.plug.light_sensor", BCSiliconPlugs.lightSensor));
        plugTimer = HELPER.addItem("item.plug.timer", () -> new ItemPluggableSimple("item.plug.timer", BCSiliconPlugs.timer));
        plugFacade = HELPER.addItem("item.plug.facade", () -> new ItemPluggableFacade("item.plug.facade"));
        // FacadeAPI.facadeItem wiring moved to a post-registration hook (see porting note above).
    }

    /** Porting note: {@code EnumRedstoneChipset#getStack} reads {@code BCItems.Silicon.REDSTONE_CHIPSET} (a
     * cross-module API field, since {@code buildcraft.api.enums} can't depend on this module's own registries
     * directly) - that field was left permanently {@code null} in this port, silently turning every redstone
     * chipset ingredient/output into {@code ItemStack.EMPTY} (which then throws "Ingredient can't contain air"
     * the moment it's wrapped in an {@code Ingredient}). Wired up here, after {@code RegisterEvent} has fired. */
    public static void commonSetup() {
        BCItems.Silicon.REDSTONE_CHIPSET = redstoneChipset.get();
        buildcraft.api.facades.FacadeAPI.facadeItem = plugFacade.get();
    }
}
