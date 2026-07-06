/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;

import buildcraft.robotics.container.ContainerZonePlanner;
import buildcraft.robotics.tile.TileZonePlanner;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> replaces the old {@code RoboticsGuis} (whose {@code
 * openGUI} called {@code player.openGui(mod, id, world, x, y, z)} - the 1.7-1.12 {@code IGuiHandler} dispatch
 * API, which doesn't exist on the modern {@code Player} at all). The real replacement is {@code
 * ServerPlayer#openMenu(MenuProvider, BlockPos)} (from NeoForge's {@code IPlayerExtension} mixin), which: (1)
 * only works server-side - {@code openGUI} is now a no-op on the client, matching this codebase's existing
 * null-safety style of silently no-opping rather than throwing; (2) allocates the real {@code containerId}/
 * {@code windowId} itself and automatically threads the given {@link BlockPos} through to the client-side
 * {@code MenuType} factory registered in {@link BCRoboticsMenus} (see its javadoc for the full round-trip).
 * Mirrors the already-ported {@code BCEnergyGuis} exactly. */
public enum BCRoboticsGuis {
    ZONE_PLANTER;

    public void openGUI(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        Level level = serverPlayer.level();
        BlockEntity tile = level.getBlockEntity(pos);
        MenuProvider provider = switch (this) {
            case ZONE_PLANTER -> tile instanceof TileZonePlanner zonePlanner
                ? simpleProvider("tile.zonePlannerBlock.name", (windowId, inv, p) -> new ContainerZonePlanner(windowId, p, zonePlanner))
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
