/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.inventory.MenuType;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.factory.container.ContainerAutoCraftItems;
import buildcraft.factory.container.ContainerChute;
import buildcraft.factory.container.ContainerDistiller;
import buildcraft.factory.container.ContainerTank;
import buildcraft.factory.gui.GuiAutoCraftItems;
import buildcraft.factory.gui.GuiChute;
import buildcraft.factory.gui.GuiDistiller;
import buildcraft.factory.gui.GuiTank;
import buildcraft.factory.tile.TileAutoWorkbenchItems;
import buildcraft.factory.tile.TileChute;
import buildcraft.factory.tile.TileDistiller_BC8;
import buildcraft.factory.tile.TileTank;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyMenus} - see
 * its javadoc for the full round-trip explanation. There's no entry here for {@code
 * BCFactoryGuis#AUTO_WORKBENCH_FLUIDS}: that block isn't even registered yet ({@code
 * BCFactoryBlocks.autoWorkbenchFluids} is commented out) and no {@code ContainerAutoWorkbenchFluids}/{@code
 * GuiAutoWorkbenchFluids} pair exists anywhere in this codebase - it predates this port and is out of scope here;
 * {@code BCFactoryGuis#openGUI} simply no-ops for that case, same as it effectively did before (the old dispatch
 * had no case for it either). */
public class BCFactoryMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCFactory.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerAutoCraftItems>> AUTO_WORKBENCH_ITEMS =
        MENU_TYPES.register("auto_workbench_items", () -> IMenuTypeExtension.create(BCFactoryMenus::createAutoWorkbenchItems));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerChute>> CHUTE =
        MENU_TYPES.register("chute", () -> IMenuTypeExtension.create(BCFactoryMenus::createChute));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerTank>> TANK =
        MENU_TYPES.register("tank", () -> IMenuTypeExtension.create(BCFactoryMenus::createTank));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerDistiller>> DISTILLER =
        MENU_TYPES.register("distiller", () -> IMenuTypeExtension.create(BCFactoryMenus::createDistiller));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the {@code MenuScreens} bindings - call
     * once from {@code BCFactory}'s constructor, alongside {@code BCFactoryModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCFactoryMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerAutoCraftItems.class, AUTO_WORKBENCH_ITEMS);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerChute.class, CHUTE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerTank.class, TANK);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerDistiller.class, DISTILLER);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(AUTO_WORKBENCH_ITEMS.get(), (ContainerAutoCraftItems menu, Inventory inv, Component title) -> new GuiAutoCraftItems(menu));
        event.register(CHUTE.get(), (ContainerChute menu, Inventory inv, Component title) -> new GuiChute(menu));
        event.register(TANK.get(), (ContainerTank menu, Inventory inv, Component title) -> new GuiTank(menu));
        event.register(DISTILLER.get(), (ContainerDistiller menu, Inventory inv, Component title) -> new GuiDistiller(menu));
    }

    private static ContainerAutoCraftItems createAutoWorkbenchItems(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileAutoWorkbenchItems autoWorkbench)) {
            throw new IllegalStateException("No TileAutoWorkbenchItems at " + pos);
        }
        ContainerAutoCraftItems c = new ContainerAutoCraftItems(windowId, inv.player, autoWorkbench);
        c.setMenuType(AUTO_WORKBENCH_ITEMS.get());
        return c;
    }

    private static ContainerChute createChute(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileChute chute)) {
            throw new IllegalStateException("No TileChute at " + pos);
        }
        ContainerChute c = new ContainerChute(windowId, inv.player, chute);
        c.setMenuType(CHUTE.get());
        return c;
    }

    private static ContainerTank createTank(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileTank tank)) {
            throw new IllegalStateException("No TileTank at " + pos);
        }
        ContainerTank c = new ContainerTank(windowId, inv.player, tank);
        c.setMenuType(TANK.get());
        return c;
    }

    private static ContainerDistiller createDistiller(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileDistiller_BC8 distiller)) {
            throw new IllegalStateException("No TileDistiller_BC8 at " + pos);
        }
        ContainerDistiller c = new ContainerDistiller(windowId, inv.player, distiller);
        c.setMenuType(DISTILLER.get());
        return c;
    }
}
