/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.inventory.MenuType;

import net.neoforged.bus.api.IEventBus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.robotics.container.ContainerZonePlanner;
import buildcraft.robotics.gui.GuiZonePlanner;
import buildcraft.robotics.tile.TileZonePlanner;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> the real replacement for {@code IGuiHandler}/{@code
 * player.openGui(...)}. Mirrors the already-ported {@code BCEnergyMenus} exactly - see its javadoc for the full
 * round-trip explanation ({@code ServerPlayer#openMenu(MenuProvider, BlockPos)} on the server, writing the
 * {@link BlockPos} into the extra-data buffer, read back here via {@code RegistryFriendlyByteBuf#readBlockPos()}
 * to reconstruct the same {@link TileZonePlanner}/{@link ContainerZonePlanner} client-side). Binding the {@code
 * MenuType} to {@link GuiZonePlanner} (the modern {@code GuiHandler} equivalent) is done via {@link
 * #registerScreens}, a listener for NeoForge's {@code RegisterMenuScreensEvent} - vanilla's own {@code
 * MenuScreens.register} is {@code private} in 1.21+, so this mod-bus event (fired client-side only) is the real,
 * public replacement for it. */
public class BCRoboticsMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCRobotics.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerZonePlanner>> ZONE_PLANNER =
        MENU_TYPES.register("zone_planner", () -> IMenuTypeExtension.create(BCRoboticsMenus::createZonePlanner));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the screen bindings - call once from
     * {@code BCRobotics}'s constructor. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCRoboticsMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerZonePlanner.class, ZONE_PLANNER);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ZONE_PLANNER.get(), (ContainerZonePlanner menu, Inventory inv, Component title) -> new GuiZonePlanner(menu));
    }

    private static ContainerZonePlanner createZonePlanner(int windowId, net.minecraft.world.entity.player.Inventory inv,
        net.minecraft.network.RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileZonePlanner zonePlanner)) {
            throw new IllegalStateException("No TileZonePlanner at " + pos);
        }
        ContainerZonePlanner c = new ContainerZonePlanner(windowId, inv.player, zonePlanner);
        c.setMenuType(ZONE_PLANNER.get());
        return c;
    }
}
