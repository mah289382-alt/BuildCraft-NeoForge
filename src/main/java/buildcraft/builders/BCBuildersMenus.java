/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders;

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

import buildcraft.builders.gui.GuiArchitectTable;
import buildcraft.builders.gui.GuiBuilder;
import buildcraft.builders.gui.GuiElectronicLibrary;
import buildcraft.builders.gui.GuiFiller;
import buildcraft.builders.gui.GuiFillerPlanner;
import buildcraft.builders.gui.GuiReplacer;
import buildcraft.builders.container.ContainerArchitectTable;
import buildcraft.builders.container.ContainerBuilder;
import buildcraft.builders.container.ContainerElectronicLibrary;
import buildcraft.builders.container.ContainerFiller;
import buildcraft.builders.container.ContainerFillerPlanner;
import buildcraft.builders.container.ContainerReplacer;
import buildcraft.builders.tile.TileArchitectTable;
import buildcraft.builders.tile.TileBuilder;
import buildcraft.builders.tile.TileElectronicLibrary;
import buildcraft.builders.tile.TileFiller;
import buildcraft.builders.tile.TileReplacer;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyMenus} - see
 * its javadoc for the full round-trip explanation. {@link #FILLER_PLANNER} is the one outlier: {@code
 * ContainerFillerPlanner} has no backing {@link BlockEntity} at all (it operates on the player's currently
 * selected {@code VolumeBox}/{@code AddonFillerPlanner}, found via {@code EnumAddonSlot
 * #getSelectingVolumeBoxAndSlot}, exactly like the old {@code ContainerFillerPlanner(player)} constructor did) -
 * its factory below simply ignores the {@link RegistryFriendlyByteBuf} (nothing was written into it; see {@code
 * BCBuildersGuis#openGUI(Player)}) instead of reading a {@link BlockPos} out of it.
 * <p>
 * {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely an
 * internal lifecycle detail - calling code reading {@code inv.player.level()} should never try to close it
 * itself, so the "resource not used in try-with-resources" inspection is a false positive here (same as
 * elsewhere in this port, e.g. {@code Tank#transferStackToTank}). */
@SuppressWarnings("resource")
public class BCBuildersMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCBuilders.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerArchitectTable>> ARCHITECT_TABLE =
        MENU_TYPES.register("architect_table", () -> IMenuTypeExtension.create(BCBuildersMenus::createArchitectTable));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerBuilder>> BUILDER =
        MENU_TYPES.register("builder", () -> IMenuTypeExtension.create(BCBuildersMenus::createBuilder));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerFiller>> FILLER =
        MENU_TYPES.register("filler", () -> IMenuTypeExtension.create(BCBuildersMenus::createFiller));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerElectronicLibrary>> LIBRARY =
        MENU_TYPES.register("library", () -> IMenuTypeExtension.create(BCBuildersMenus::createLibrary));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerReplacer>> REPLACER =
        MENU_TYPES.register("replacer", () -> IMenuTypeExtension.create(BCBuildersMenus::createReplacer));

    /** See this class's javadoc - unlike every other entry here, this factory doesn't read a {@link BlockPos}
     * out of {@code data} at all, since {@code ContainerFillerPlanner} isn't backed by a tile/block position. */
    public static final DeferredHolder<MenuType<?>, MenuType<ContainerFillerPlanner>> FILLER_PLANNER =
        MENU_TYPES.register("filler_planner", () -> IMenuTypeExtension.create(BCBuildersMenus::createFillerPlanner));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the {@code MenuScreens} bindings - call
     * once from {@code BCBuilders}'s constructor, alongside {@code BCBuildersModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCBuildersMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerArchitectTable.class, ARCHITECT_TABLE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerBuilder.class, BUILDER);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerFiller.class, FILLER);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerElectronicLibrary.class, LIBRARY);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerReplacer.class, REPLACER);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerFillerPlanner.class, FILLER_PLANNER);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ARCHITECT_TABLE.get(), (ContainerArchitectTable menu, Inventory unusedInv, Component unusedTitle) -> new GuiArchitectTable(menu));
        event.register(BUILDER.get(), (ContainerBuilder menu, Inventory unusedInv, Component unusedTitle) -> new GuiBuilder(menu));
        event.register(FILLER.get(), (ContainerFiller menu, Inventory unusedInv, Component unusedTitle) -> new GuiFiller(menu));
        event.register(LIBRARY.get(), (ContainerElectronicLibrary menu, Inventory unusedInv, Component unusedTitle) -> new GuiElectronicLibrary(menu));
        event.register(REPLACER.get(), (ContainerReplacer menu, Inventory unusedInv, Component unusedTitle) -> new GuiReplacer(menu));
        event.register(FILLER_PLANNER.get(), (ContainerFillerPlanner menu, Inventory unusedInv, Component unusedTitle) -> new GuiFillerPlanner(menu));
    }

    private static ContainerArchitectTable createArchitectTable(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileArchitectTable architectTable)) {
            throw new IllegalStateException("No TileArchitectTable at " + pos);
        }
        ContainerArchitectTable c = new ContainerArchitectTable(windowId, inv.player, architectTable);
        c.setMenuType(ARCHITECT_TABLE.get());
        return c;
    }

    private static ContainerBuilder createBuilder(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileBuilder builder)) {
            throw new IllegalStateException("No TileBuilder at " + pos);
        }
        ContainerBuilder c = new ContainerBuilder(windowId, inv.player, builder);
        c.setMenuType(BUILDER.get());
        return c;
    }

    private static ContainerFiller createFiller(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileFiller filler)) {
            throw new IllegalStateException("No TileFiller at " + pos);
        }
        ContainerFiller c = new ContainerFiller(windowId, inv.player, filler);
        c.setMenuType(FILLER.get());
        return c;
    }

    private static ContainerElectronicLibrary createLibrary(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileElectronicLibrary library)) {
            throw new IllegalStateException("No TileElectronicLibrary at " + pos);
        }
        ContainerElectronicLibrary c = new ContainerElectronicLibrary(windowId, inv.player, library);
        c.setMenuType(LIBRARY.get());
        return c;
    }

    private static ContainerReplacer createReplacer(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileReplacer replacer)) {
            throw new IllegalStateException("No TileReplacer at " + pos);
        }
        ContainerReplacer c = new ContainerReplacer(windowId, inv.player, replacer);
        c.setMenuType(REPLACER.get());
        return c;
    }

    /** No {@link BlockPos} to read - see this class's javadoc. */
    private static ContainerFillerPlanner createFillerPlanner(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        ContainerFillerPlanner c = new ContainerFillerPlanner(windowId, inv.player);
        c.setMenuType(FILLER_PLANNER.get());
        return c;
    }
}
