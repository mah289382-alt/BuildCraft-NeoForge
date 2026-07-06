/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;

import buildcraft.core.list.ContainerList;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyGuis} - see
 * its javadoc for the full explanation of why {@code player.openGui(mod, id, world, x, y, z)} was replaced by
 * {@code ServerPlayer#openMenu}. {@link #LIST} has no backing tile/{@link BlockPos} at all (see {@code
 * BCCoreMenus}'s javadoc) - {@link #openGUI(Player)} uses {@code ServerPlayer#openMenu(MenuProvider, Consumer)}
 * with a no-op extra-data writer instead of the {@code (MenuProvider, BlockPos)} overload. */
public enum BCCoreGuis {
    LIST;

    public void openGUI(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        MenuProvider provider = simpleProvider("tile.core.list.name",
            (windowId, inv, p) -> new ContainerList(windowId, p));
        serverPlayer.openMenu(provider, buf -> {});
    }

    /** No-op without a known tile position - kept only for source compatibility with old call sites. {@link
     * #LIST} (the only value in this enum) never had a block position to begin with - see {@link
     * #openGUI(Player)}. */
    public void openGUI(Player player, BlockPos pos) {}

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
