/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;

import buildcraft.energy.container.ContainerDynamoMJ;
import buildcraft.energy.container.ContainerEngineIron_BC8;
import buildcraft.energy.container.ContainerEngineRF;
import buildcraft.energy.container.ContainerEngineStone_BC8;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineIron_BC8;
import buildcraft.energy.tile.TileEngineRF;
import buildcraft.energy.tile.TileEngineStone_BC8;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> {@code player.openGui(mod, id, world, x, y, z)} (the
 * 1.7-1.12 {@code IGuiHandler} dispatch API) doesn't exist on the modern {@code Player} at all. The real
 * replacement is {@code ServerPlayer#openMenu(MenuProvider, BlockPos)} (from NeoForge's {@code IPlayerExtension}
 * mixin), which: (1) only works server-side - {@code openGUI} is now a no-op on the client, matching this
 * codebase's existing null-safety style of silently no-opping rather than throwing; (2) allocates the real
 * {@code containerId}/{@code windowId} itself and automatically threads the given {@link BlockPos} through to the
 * client-side {@code MenuType} factory registered in {@link BCEnergyMenus} (see its javadoc for the full
 * round-trip). The old {@code BCEnergyGuis.get(int id)}/ordinal-based dispatch is no longer used to open GUIs
 * (each {@code MenuProvider} below is constructed directly, by tile type, instead of by ordinal) but is kept
 * since {@code BCEnergyProxy#getServerGuiElement}/{@code getClientGuiElement} may still reference it - removed
 * together with those once nothing else depends on the id-based path. */
public enum BCEnergyGuis {
    ENGINE_STONE,
    ENGINE_IRON,
    ENGINE_RF,
    DYNAMO_MJ;

    public static final BCEnergyGuis[] VALUES = values();

    public static BCEnergyGuis get(int id) {
        if (id < 0 || id >= VALUES.length) return null;
        return VALUES[id];
    }

    /** No-op without a known tile position - kept only for source compatibility with old call sites. Prefer
     * {@link #openGUI(Player, BlockPos)}. */
    public void openGUI(Player player) {}

    public void openGUI(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        Level level = serverPlayer.level();
        BlockEntity tile = level.getBlockEntity(pos);
        MenuProvider provider = switch (this) {
            case ENGINE_STONE -> tile instanceof TileEngineStone_BC8 stone
                ? simpleProvider("tile.engineStone.name", (windowId, inv, p) -> new ContainerEngineStone_BC8(windowId, p, stone))
                : null;
            case ENGINE_IRON -> tile instanceof TileEngineIron_BC8 iron
                ? simpleProvider("tile.engineIron.name", (windowId, inv, p) -> new ContainerEngineIron_BC8(windowId, p, iron))
                : null;
            case ENGINE_RF -> tile instanceof TileEngineRF rf
                ? simpleProvider("tile.engineRf.name", (windowId, inv, p) -> new ContainerEngineRF(windowId, p, rf))
                : null;
            case DYNAMO_MJ -> tile instanceof TileDynamoMJ dynamo
                ? simpleProvider("tile.mjDynamo.name", (windowId, inv, p) -> new ContainerDynamoMJ(windowId, p, dynamo))
                : null;
        };
        if (provider == null) return;
        serverPlayer.openMenu(provider, pos);
    }

    private interface MenuFactory {
        net.minecraft.world.inventory.AbstractContainerMenu create(int windowId, net.minecraft.world.entity.player.Inventory inv, Player player);
    }

    private static MenuProvider simpleProvider(String titleKey, MenuFactory factory) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable(titleKey);
            }

            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int windowId, net.minecraft.world.entity.player.Inventory inv, Player player) {
                return factory.create(windowId, inv, player);
            }
        };
    }
}
