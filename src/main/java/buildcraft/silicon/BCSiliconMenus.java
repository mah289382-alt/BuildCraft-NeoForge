/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.silicon.container.ContainerAdvancedCraftingTable;
import buildcraft.silicon.container.ContainerAssemblyTable;
import buildcraft.silicon.container.ContainerGate;
import buildcraft.silicon.container.ContainerIntegrationTable;
import buildcraft.silicon.gui.GuiAdvancedCraftingTable;
import buildcraft.silicon.gui.GuiAssemblyTable;
import buildcraft.silicon.gui.GuiGate;
import buildcraft.silicon.gui.GuiIntegrationTable;
import buildcraft.silicon.plug.PluggableGate;
import buildcraft.silicon.tile.TileAdvancedCraftingTable;
import buildcraft.silicon.tile.TileAssemblyTable;
import buildcraft.silicon.tile.TileIntegrationTable;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyMenus} - see
 * its javadoc for the full round-trip explanation. {@link #GATE} is the one outlier: the old dispatch packed an
 * extra {@code Direction} ordinal (which side of the pipe the gate plug sits on - one {@code IPipeHolder} can
 * have a different gate on each of its 6 sides) into the legacy GUI id via {@code (data &lt;&lt; 8) | ordinal()}
 * (see {@code BCSiliconGuis#openGui(Player, BlockPos, int)} and its caller, {@code PluggableGate
 * #onPipePlayerCheck}/equivalent). A {@link BlockPos} alone can't disambiguate which gate to open, so {@link
 * #createGate} below reads a {@link Direction} immediately after the {@link BlockPos} - written by {@code
 * BCSiliconGuis#openGui(Player, BlockPos, int)} via {@code ServerPlayer#openMenu(MenuProvider, Consumer)} (the
 * extra-data-writer overload, confirmed to exist on NeoForge's {@code IPlayerExtension} - the {@code (MenuProvider,
 * BlockPos)} convenience overload used by every other entry in this codebase is just this same overload with a
 * {@code buf -> buf.writeBlockPos(pos)} writer, so writing one extra value after the position is exactly as
 * supported). */
public class BCSiliconMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCSilicon.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerAssemblyTable>> ASSEMBLY_TABLE =
        MENU_TYPES.register("assembly_table", () -> IMenuTypeExtension.create(BCSiliconMenus::createAssemblyTable));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerAdvancedCraftingTable>> ADVANCED_CRAFTING_TABLE =
        MENU_TYPES.register("advanced_crafting_table", () -> IMenuTypeExtension.create(BCSiliconMenus::createAdvancedCraftingTable));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerIntegrationTable>> INTEGRATION_TABLE =
        MENU_TYPES.register("integration_table", () -> IMenuTypeExtension.create(BCSiliconMenus::createIntegrationTable));

    /** See this class's javadoc - reads an extra {@link Direction} after the {@link BlockPos}. */
    public static final DeferredHolder<MenuType<?>, MenuType<ContainerGate>> GATE =
        MENU_TYPES.register("gate", () -> IMenuTypeExtension.create(BCSiliconMenus::createGate));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the {@code MenuScreens} bindings - call
     * once from {@code BCSilicon}'s constructor, alongside {@code BCSiliconModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCSiliconMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerAssemblyTable.class, ASSEMBLY_TABLE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerAdvancedCraftingTable.class, ADVANCED_CRAFTING_TABLE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerIntegrationTable.class, INTEGRATION_TABLE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerGate.class, GATE);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ASSEMBLY_TABLE.get(), (ContainerAssemblyTable menu, Inventory inv, Component title) -> new GuiAssemblyTable(menu));
        event.register(ADVANCED_CRAFTING_TABLE.get(), (ContainerAdvancedCraftingTable menu, Inventory inv, Component title) -> new GuiAdvancedCraftingTable(menu));
        event.register(INTEGRATION_TABLE.get(), (ContainerIntegrationTable menu, Inventory inv, Component title) -> new GuiIntegrationTable(menu));
        event.register(GATE.get(), (ContainerGate menu, Inventory inv, Component title) -> new GuiGate(menu));
    }

    private static ContainerAssemblyTable createAssemblyTable(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileAssemblyTable assemblyTable)) {
            throw new IllegalStateException("No TileAssemblyTable at " + pos);
        }
        ContainerAssemblyTable c = new ContainerAssemblyTable(windowId, inv.player, assemblyTable);
        c.setMenuType(ASSEMBLY_TABLE.get());
        return c;
    }

    private static ContainerAdvancedCraftingTable createAdvancedCraftingTable(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileAdvancedCraftingTable advancedCraftingTable)) {
            throw new IllegalStateException("No TileAdvancedCraftingTable at " + pos);
        }
        ContainerAdvancedCraftingTable c = new ContainerAdvancedCraftingTable(windowId, inv.player, advancedCraftingTable);
        c.setMenuType(ADVANCED_CRAFTING_TABLE.get());
        return c;
    }

    private static ContainerIntegrationTable createIntegrationTable(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileIntegrationTable integrationTable)) {
            throw new IllegalStateException("No TileIntegrationTable at " + pos);
        }
        ContainerIntegrationTable c = new ContainerIntegrationTable(windowId, inv.player, integrationTable);
        c.setMenuType(INTEGRATION_TABLE.get());
        return c;
    }

    /** Reads the extra {@link Direction} written after the {@link BlockPos} - see this class's javadoc. */
    private static ContainerGate createGate(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        Direction gateSide = Direction.from3DDataValue(data.readVarInt());
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof IPipeHolder holder)) {
            throw new IllegalStateException("No IPipeHolder at " + pos);
        }
        PipePluggable plug = holder.getPluggable(gateSide);
        if (!(plug instanceof PluggableGate gate)) {
            throw new IllegalStateException("No PluggableGate on side " + gateSide + " at " + pos);
        }
        ContainerGate c = new ContainerGate(windowId, inv.player, gate.logic);
        c.setMenuType(GATE.get());
        return c;
    }
}
