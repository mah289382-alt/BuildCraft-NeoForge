/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.transport;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import buildcraft.api.transport.pipe.IPipe;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pipe.PipeBehaviour;

import buildcraft.transport.container.ContainerDiamondPipe;
import buildcraft.transport.container.ContainerDiamondWoodPipe;
import buildcraft.transport.container.ContainerEmzuliPipe_BC8;
import buildcraft.transport.container.ContainerFilteredBuffer_BC8;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourEmzuli;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;
import buildcraft.transport.tile.TileFilteredBuffer;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyGuis} - see
 * its javadoc for the full explanation of why {@code player.openGui(mod, id, world, x, y, z)} was replaced by
 * {@code ServerPlayer#openMenu(MenuProvider, BlockPos)}. {@code BCTransportGuis#get(int id)} (ordinal lookup) is
 * kept since {@code BCTransportProxy} may still reference it (mirrors {@code BCEnergyGuis#get}). The old {@code
 * openGui(Player)} no-arg overload (which used to call {@code openGui(player, 0, -1, 0)} - a sentinel y=-1
 * position that never resolved to a real tile) is kept as a pure no-op for source compatibility: every real
 * caller of a {@code BCTransportGuis} value passes a genuine {@link BlockPos} (see {@code
 * BCTransportMenus}'s javadoc), so there was nothing meaningful to preserve from that sentinel path. */
public enum BCTransportGuis {
    FILTERED_BUFFER,
    PIPE_DIAMOND,
    PIPE_DIAMOND_WOOD,
    PIPE_EMZULI;

    public static final BCTransportGuis[] VALUES = values();

    public static BCTransportGuis get(int id) {
        if (id < 0 || id >= VALUES.length) return null;
        return VALUES[id];
    }

    /** No-op - see this class's javadoc. Prefer {@link #openGui(Player, BlockPos)}. */
    public void openGui(Player player) {}

    public void openGui(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        Level level = serverPlayer.level();
        BlockEntity tile = level.getBlockEntity(pos);
        MenuProvider provider = switch (this) {
            case FILTERED_BUFFER -> tile instanceof TileFilteredBuffer filteredBuffer
                ? simpleProvider("tile.filtered_buffer.name", (windowId, inv, p) -> new ContainerFilteredBuffer_BC8(windowId, p, filteredBuffer))
                : null;
            case PIPE_DIAMOND -> {
                PipeBehaviourDiamond behaviour = getBehaviour(tile, PipeBehaviourDiamond.class);
                yield behaviour == null ? null
                    : simpleProvider("tile.pipe_diamond.name", (windowId, inv, p) -> new ContainerDiamondPipe(windowId, p, behaviour));
            }
            case PIPE_DIAMOND_WOOD -> {
                PipeBehaviourWoodDiamond behaviour = getBehaviour(tile, PipeBehaviourWoodDiamond.class);
                yield behaviour == null ? null
                    : simpleProvider("tile.pipe_diamond_wood.name", (windowId, inv, p) -> new ContainerDiamondWoodPipe(windowId, p, behaviour));
            }
            case PIPE_EMZULI -> {
                PipeBehaviourEmzuli behaviour = getBehaviour(tile, PipeBehaviourEmzuli.class);
                yield behaviour == null ? null
                    : simpleProvider("tile.pipe_emzuli.name", (windowId, inv, p) -> new ContainerEmzuliPipe_BC8(windowId, p, behaviour));
            }
        };
        if (provider == null) return;
        serverPlayer.openMenu(provider, pos);
    }

    /** Also called from {@code openGui(Player, int, int, int)} call sites that pass raw coordinates - kept for
     * source compatibility, forwards straight to {@link #openGui(Player, BlockPos)}. */
    public void openGui(Player player, int x, int y, int z) {
        openGui(player, new BlockPos(x, y, z));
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

    private interface MenuFactory {
        AbstractContainerMenu create(int windowId, Inventory inv, Player player);
    }

    private static MenuProvider simpleProvider(String titleKey, MenuFactory factory) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable(titleKey);
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory inv, Player player) {
                return factory.create(windowId, inv, player);
            }
        };
    }
}
