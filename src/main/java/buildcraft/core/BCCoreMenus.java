/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.core.list.ContainerList;
import buildcraft.core.list.GuiList;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyMenus} - see
 * its javadoc for the full round-trip explanation. {@code ContainerList} (like {@code
 * buildcraft.builders.container.ContainerFillerPlanner}) has no backing {@code BlockEntity}/{@code BlockPos} at
 * all - it reads the {@code IList} item directly off {@code Player#getMainHandItem()}/{@code getOffhandItem()}
 * (see {@code ContainerList#getListItemStack}) - so {@link #createList} below simply ignores the {@link
 * RegistryFriendlyByteBuf} instead of reading a {@code BlockPos} out of it. */
public class BCCoreMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCCore.MODID);

    /** No {@code BlockPos} to read - see this class's javadoc. */
    public static final DeferredHolder<MenuType<?>, MenuType<ContainerList>> LIST =
        MENU_TYPES.register("list", () -> IMenuTypeExtension.create(BCCoreMenus::createList));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the {@code MenuScreens} bindings - call
     * once from {@code BCCore}'s constructor, alongside {@code BCCoreModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCCoreMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerList.class, LIST);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(LIST.get(), (ContainerList menu, Inventory inv, Component title) -> new GuiList(menu));
    }

    /** No {@code BlockPos} to read - see this class's javadoc. */
    private static ContainerList createList(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        ContainerList c = new ContainerList(windowId, inv.player);
        c.setMenuType(LIST.get());
        return c;
    }
}
