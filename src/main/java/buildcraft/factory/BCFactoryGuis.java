/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import buildcraft.factory.container.ContainerAutoCraftItems;
import buildcraft.factory.container.ContainerChute;
import buildcraft.factory.container.ContainerDistiller;
import buildcraft.factory.container.ContainerTank;
import buildcraft.factory.tile.TileAutoWorkbenchItems;
import buildcraft.factory.tile.TileChute;
import buildcraft.factory.tile.TileDistiller_BC8;
import buildcraft.factory.tile.TileTank;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyGuis} - see
 * its javadoc for the full explanation of why {@code player.openGui(mod, id, world, x, y, z)} was replaced by
 * {@code ServerPlayer#openMenu(MenuProvider, BlockPos)}. {@link #AUTO_WORKBENCH_FLUIDS} has no {@link
 * BCFactoryMenus} entry at all (see that class's javadoc) - its case below always resolves to {@code null} (a
 * no-op), matching its previous behaviour (the old {@code getServerGuiElement} dispatch had no case for it
 * either, since the block it's opened from isn't registered). */
public enum BCFactoryGuis {
    AUTO_WORKBENCH_ITEMS,
    AUTO_WORKBENCH_FLUIDS,
    CHUTE,
    TANK,
    DISTILLER;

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
            case AUTO_WORKBENCH_ITEMS -> tile instanceof TileAutoWorkbenchItems autoWorkbench
                ? simpleProvider("tile.autoworkbench_item.name", (windowId, inv, p) -> new ContainerAutoCraftItems(windowId, p, autoWorkbench))
                : null;
            // No container/screen exists for this tile anywhere in this codebase yet - see this class's javadoc.
            case AUTO_WORKBENCH_FLUIDS -> null;
            case CHUTE -> tile instanceof TileChute chute
                ? simpleProvider("tile.chute.name", (windowId, inv, p) -> new ContainerChute(windowId, p, chute))
                : null;
            case TANK -> tile instanceof TileTank tank
                ? simpleProvider("tile.tank.name", (windowId, inv, p) -> new ContainerTank(windowId, p, tank))
                : null;
            case DISTILLER -> tile instanceof TileDistiller_BC8 distiller
                ? simpleProvider("tile.distiller.name", (windowId, inv, p) -> new ContainerDistiller(windowId, p, distiller))
                : null;
        };
        if (provider == null) return;
        serverPlayer.openMenu(provider, pos);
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
