/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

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

import buildcraft.api.transport.pipe.IPipe;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pipe.PipeBehaviour;

import buildcraft.transport.container.ContainerDiamondPipe;
import buildcraft.transport.container.ContainerDiamondWoodPipe;
import buildcraft.transport.container.ContainerEmzuliPipe_BC8;
import buildcraft.transport.container.ContainerFilteredBuffer_BC8;
import buildcraft.transport.gui.GuiDiamondPipe;
import buildcraft.transport.gui.GuiDiamondWoodPipe;
import buildcraft.transport.gui.GuiEmzuliPipe_BC8;
import buildcraft.transport.gui.GuiFilteredBuffer;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourEmzuli;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;
import buildcraft.transport.tile.TileFilteredBuffer;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyMenus} - see
 * its javadoc for the full round-trip explanation. Every entry here (including {@link #FILTERED_BUFFER}) reads a
 * real {@link BlockPos} - unlike {@code buildcraft.builders.BCBuildersMenus#FILLER_PLANNER}/{@code
 * buildcraft.core.BCCoreMenus#LIST}, {@code TileFilteredBuffer} (backing {@link #FILTERED_BUFFER}) is a real
 * block entity and every real call site ({@code BlockFilteredBuffer#useItemOn}-equivalent) passes the block's
 * own position; the old {@code BCTransportGuis#openGui(Player)} no-arg overload (which called {@code
 * openGui(player, 0, -1, 0)}, a sentinel that never resolved to a real tile) was dead code with no real caller -
 * see {@code BCTransportGuis}'s javadoc. */
public class BCTransportMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCTransport.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerFilteredBuffer_BC8>> FILTERED_BUFFER =
        MENU_TYPES.register("filtered_buffer", () -> IMenuTypeExtension.create(BCTransportMenus::createFilteredBuffer));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerDiamondPipe>> PIPE_DIAMOND =
        MENU_TYPES.register("pipe_diamond", () -> IMenuTypeExtension.create(BCTransportMenus::createDiamondPipe));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerDiamondWoodPipe>> PIPE_DIAMOND_WOOD =
        MENU_TYPES.register("pipe_diamond_wood", () -> IMenuTypeExtension.create(BCTransportMenus::createDiamondWoodPipe));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerEmzuliPipe_BC8>> PIPE_EMZULI =
        MENU_TYPES.register("pipe_emzuli", () -> IMenuTypeExtension.create(BCTransportMenus::createEmzuliPipe));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the {@code MenuScreens} bindings - call
     * once from {@code BCTransport}'s constructor, alongside {@code BCTransportModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCTransportMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerFilteredBuffer_BC8.class, FILTERED_BUFFER);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerDiamondPipe.class, PIPE_DIAMOND);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerDiamondWoodPipe.class, PIPE_DIAMOND_WOOD);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerEmzuliPipe_BC8.class, PIPE_EMZULI);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(FILTERED_BUFFER.get(), (ContainerFilteredBuffer_BC8 menu, Inventory inv, Component title) -> new GuiFilteredBuffer(menu));
        event.register(PIPE_DIAMOND.get(), (ContainerDiamondPipe menu, Inventory inv, Component title) -> new GuiDiamondPipe(menu));
        event.register(PIPE_DIAMOND_WOOD.get(), (ContainerDiamondWoodPipe menu, Inventory inv, Component title) -> new GuiDiamondWoodPipe(menu));
        event.register(PIPE_EMZULI.get(), (ContainerEmzuliPipe_BC8 menu, Inventory inv, Component title) -> new GuiEmzuliPipe_BC8(menu));
    }

    private static ContainerFilteredBuffer_BC8 createFilteredBuffer(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileFilteredBuffer filteredBuffer)) {
            throw new IllegalStateException("No TileFilteredBuffer at " + pos);
        }
        ContainerFilteredBuffer_BC8 c = new ContainerFilteredBuffer_BC8(windowId, inv.player, filteredBuffer);
        c.setMenuType(FILTERED_BUFFER.get());
        return c;
    }

    private static ContainerDiamondPipe createDiamondPipe(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        PipeBehaviourDiamond behaviour = getBehaviour(tile, PipeBehaviourDiamond.class);
        if (behaviour == null) {
            throw new IllegalStateException("No PipeBehaviourDiamond at " + pos);
        }
        ContainerDiamondPipe c = new ContainerDiamondPipe(windowId, inv.player, behaviour);
        c.setMenuType(PIPE_DIAMOND.get());
        return c;
    }

    private static ContainerDiamondWoodPipe createDiamondWoodPipe(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        PipeBehaviourWoodDiamond behaviour = getBehaviour(tile, PipeBehaviourWoodDiamond.class);
        if (behaviour == null) {
            throw new IllegalStateException("No PipeBehaviourWoodDiamond at " + pos);
        }
        ContainerDiamondWoodPipe c = new ContainerDiamondWoodPipe(windowId, inv.player, behaviour);
        c.setMenuType(PIPE_DIAMOND_WOOD.get());
        return c;
    }

    private static ContainerEmzuliPipe_BC8 createEmzuliPipe(int windowId, Inventory inv, RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        PipeBehaviourEmzuli behaviour = getBehaviour(tile, PipeBehaviourEmzuli.class);
        if (behaviour == null) {
            throw new IllegalStateException("No PipeBehaviourEmzuli at " + pos);
        }
        ContainerEmzuliPipe_BC8 c = new ContainerEmzuliPipe_BC8(windowId, inv.player, behaviour);
        c.setMenuType(PIPE_EMZULI.get());
        return c;
    }

    private static <T extends PipeBehaviour> T getBehaviour(BlockEntity tile, Class<T> type) {
        if (!(tile instanceof IPipeHolder holder)) {
            return null;
        }
        IPipe pipe = holder.getPipe();
        if (pipe == null) {
            return null;
        }
        PipeBehaviour behaviour = pipe.getBehaviour();
        return type.isInstance(behaviour) ? type.cast(behaviour) : null;
    }
}
