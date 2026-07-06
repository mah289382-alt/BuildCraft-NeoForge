/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.silicon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.lib.misc.MessageUtil;

import buildcraft.silicon.container.ContainerAdvancedCraftingTable;
import buildcraft.silicon.container.ContainerAssemblyTable;
import buildcraft.silicon.container.ContainerGate;
import buildcraft.silicon.container.ContainerIntegrationTable;
import buildcraft.silicon.plug.PluggableGate;
import buildcraft.silicon.tile.TileAdvancedCraftingTable;
import buildcraft.silicon.tile.TileAssemblyTable;
import buildcraft.silicon.tile.TileIntegrationTable;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyGuis} - see
 * its javadoc for the full explanation of why {@code player.openGui(mod, id, world, x, y, z)} was replaced by
 * {@code ServerPlayer#openMenu}. {@link #GATE} is the one outlier here: the old {@code openGui(Player, BlockPos,
 * int)} packed an extra {@code Direction} ordinal (which pluggable side to open) into the legacy id via {@code
 * (data &lt;&lt; 8) | ordinal()} - that's now written as a second value, right after the {@link BlockPos}, via
 * {@code ServerPlayer#openMenu(MenuProvider, Consumer)} (see {@link BCSiliconMenus}'s javadoc for confirmation
 * that overload exists and supports this). The {@code MessageUtil.doDelayedServer(...)
 * .sendMessage(ContainerGate.ID_VALID_STATEMENTS)} call the old {@code BCSiliconProxy#getServerGuiElement} made
 * right after constructing a {@code ContainerGate} is preserved below, in the {@link #openGui(Player, BlockPos,
 * int)} case for {@link #GATE}. */
public enum BCSiliconGuis {
    ASSEMBLY_TABLE,
    ADVANCED_CRAFTING_TABLE,
    INTEGRATION_TABLE,
    GATE;

    /** No-op without a known tile position - kept only for source compatibility with old call sites. Prefer
     * {@link #openGUI(Player, BlockPos)}. */
    public void openGUI(Player player) {}

    public void openGUI(Player player, BlockPos pos) {
        openGui(player, pos, 0);
    }

    public void openGui(Player player, BlockPos pos, int data) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        Level level = serverPlayer.level();
        BlockEntity tile = level.getBlockEntity(pos);
        MenuProvider provider = switch (this) {
            case ASSEMBLY_TABLE -> tile instanceof TileAssemblyTable assemblyTable
                ? simpleProvider("tile.assembly_table.name", (windowId, inv, p) -> new ContainerAssemblyTable(windowId, p, assemblyTable))
                : null;
            case ADVANCED_CRAFTING_TABLE -> tile instanceof TileAdvancedCraftingTable advancedCraftingTable
                ? simpleProvider("tile.advanced_crafting_table.name", (windowId, inv, p) -> new ContainerAdvancedCraftingTable(windowId, p, advancedCraftingTable))
                : null;
            case INTEGRATION_TABLE -> tile instanceof TileIntegrationTable integrationTable
                ? simpleProvider("tile.integration_table.name", (windowId, inv, p) -> new ContainerIntegrationTable(windowId, p, integrationTable))
                : null;
            case GATE -> {
                Direction gateSide = Direction.from3DDataValue(data);
                if (tile instanceof IPipeHolder holder) {
                    PipePluggable plug = holder.getPluggable(gateSide);
                    if (plug instanceof PluggableGate gate) {
                        yield simpleProvider("tile.gate.name", (windowId, inv, p) -> {
                            ContainerGate container = new ContainerGate(windowId, p, gate.logic);
                            MessageUtil.doDelayedServer(() -> container.sendMessage(ContainerGate.ID_VALID_STATEMENTS));
                            return container;
                        });
                    }
                }
                yield null;
            }
        };
        if (provider == null) return;
        if (this == GATE) {
            Direction gateSide = Direction.from3DDataValue(data);
            serverPlayer.openMenu(provider, buf -> {
                buf.writeBlockPos(pos);
                buf.writeVarInt(gateSide.get3DDataValue());
            });
        } else {
            serverPlayer.openMenu(provider, pos);
        }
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
