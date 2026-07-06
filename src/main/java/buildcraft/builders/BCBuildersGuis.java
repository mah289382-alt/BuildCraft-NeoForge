/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.builders;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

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

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> mirrors {@code buildcraft.energy.BCEnergyGuis} - see
 * its javadoc for the full explanation of why {@code player.openGui(mod, id, world, x, y, z)} was replaced by
 * {@code ServerPlayer#openMenu(MenuProvider, BlockPos)}. {@link #FILLER_PLANNER} is the one case here with no
 * real tile/{@link BlockPos} (it's opened directly off the player's selected {@code VolumeBox} addon, by {@code
 * AddonFillerPlanner#openGUI}/{@code openGUI(Player)}, with no block involved at all) - it uses {@code
 * ServerPlayer#openMenu(MenuProvider, Consumer)} with a no-op extra-data writer instead of the {@code
 * (MenuProvider, BlockPos)} overload, and its {@link BCBuildersMenus} factory simply never reads anything out of
 * the buffer (see that class's javadoc). The old {@code BCBuildersGuis.get(int id)}-equivalent ordinal dispatch
 * never existed as a named method here (unlike {@code BCEnergyGuis}) since nothing outside this enum ever looked
 * up a {@code BCBuildersGuis} value by ordinal directly. */
public enum BCBuildersGuis {
    ARCHITECT,
    BUILDER,
    FILLER,
    LIBRARY,
    REPLACER,
    FILLER_PLANNER;

    /** No-op without a known tile position - kept only for source compatibility with old call sites. Prefer
     * {@link #openGUI(Player, BlockPos)}. The one real caller of this overload is {@link #FILLER_PLANNER}
     * (via {@code AddonFillerPlanner}), which is special-cased below since it has no block position at all. */
    public void openGUI(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (this == FILLER_PLANNER) {
            MenuProvider provider = simpleProvider("tile.builders.fillerPlanner.name",
                (windowId, inv, p) -> new ContainerFillerPlanner(windowId, p));
            serverPlayer.openMenu(provider, buf -> {});
        }
    }

    public void openGUI(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Client-side (or non-server) callers can't actually open a menu - the server is the only side
            // that allocates a real windowId. Matches this codebase's existing null-safety/no-op style.
            return;
        }
        Level level = serverPlayer.level();
        BlockEntity tile = level.getBlockEntity(pos);
        MenuProvider provider = switch (this) {
            case ARCHITECT -> tile instanceof TileArchitectTable architectTable
                ? simpleProvider("tile.architect.name", (windowId, inv, p) -> new ContainerArchitectTable(windowId, p, architectTable))
                : null;
            case BUILDER -> tile instanceof TileBuilder builder
                ? simpleProvider("tile.builder.name", (windowId, inv, p) -> new ContainerBuilder(windowId, p, builder))
                : null;
            case FILLER -> tile instanceof TileFiller filler
                ? simpleProvider("tile.filler.name", (windowId, inv, p) -> new ContainerFiller(windowId, p, filler))
                : null;
            case LIBRARY -> tile instanceof TileElectronicLibrary library
                ? simpleProvider("tile.library.name", (windowId, inv, p) -> new ContainerElectronicLibrary(windowId, p, library))
                : null;
            case REPLACER -> tile instanceof TileReplacer replacer
                ? simpleProvider("tile.replacer.name", (windowId, inv, p) -> new ContainerReplacer(windowId, p, replacer))
                : null;
            // FILLER_PLANNER has no block position at all - see #openGUI(Player) above.
            case FILLER_PLANNER -> null;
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
