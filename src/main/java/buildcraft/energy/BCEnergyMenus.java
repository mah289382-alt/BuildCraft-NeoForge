/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.MenuType;

import net.neoforged.bus.api.IEventBus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import buildcraft.energy.client.gui.GuiDynamoMJ;
import buildcraft.energy.client.gui.GuiEngineIron_BC8;
import buildcraft.energy.client.gui.GuiEngineRF;
import buildcraft.energy.client.gui.GuiEngineStone_BC8;
import buildcraft.energy.container.ContainerDynamoMJ;
import buildcraft.energy.container.ContainerEngineIron_BC8;
import buildcraft.energy.container.ContainerEngineRF;
import buildcraft.energy.container.ContainerEngineStone_BC8;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineIron_BC8;
import buildcraft.energy.tile.TileEngineRF;
import buildcraft.energy.tile.TileEngineStone_BC8;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21+):</b> the real replacement for {@code IGuiHandler}/{@code
 * player.openGui(...)}. Each container gets a {@link MenuType} registered via a {@link DeferredRegister}
 * (mirroring the {@code DeferredRegister}-based patterns already established elsewhere in this codebase, e.g.
 * {@code RegistrationHelper}'s {@code BLOCK_ENTITY_TYPES}). The factory passed to {@link IMenuTypeExtension#create}
 * is the client-side reconstruction path: the server opens the menu via {@code ServerPlayer#openMenu(MenuProvider,
 * BlockPos)} (see {@code BCEnergyGuis}), which automatically writes the given {@link BlockPos} into the extra-data
 * buffer (consumed here via {@code FriendlyByteBuf#readBlockPos()}, matching {@code IPlayerExtension#openMenu}'s
 * javadoc); the client then looks up the {@link BlockEntity} at that position from its own {@link Level} and
 * constructs the matching container, exactly like vanilla's {@code FurnaceMenu}/{@code CrafterMenu} do internally
 * (those don't need a BlockPos since their factories are simpler, but the wiring shape - {@code MenuType.register}
 * + a {@code (windowId, inv) -> menu} or {@code (windowId, inv, data) -> menu} factory - is the same one used by
 * vanilla's own {@code MenuType} constants). Binding a {@code MenuType} to its {@code Screen} constructor (the
 * modern {@code GuiHandler} equivalent) is done via {@link #registerScreens}, a listener for NeoForge's {@code
 * RegisterMenuScreensEvent} - vanilla's own {@code MenuScreens.register} is {@code private} in 1.21+, so this
 * mod-bus event (fired client-side only) is the real, public replacement for it. */
public class BCEnergyMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(Registries.MENU, BCEnergy.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerEngineStone_BC8>> ENGINE_STONE =
        MENU_TYPES.register("engine_stone", () -> IMenuTypeExtension.create(BCEnergyMenus::createEngineStone));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerEngineIron_BC8>> ENGINE_IRON =
        MENU_TYPES.register("engine_iron", () -> IMenuTypeExtension.create(BCEnergyMenus::createEngineIron));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerEngineRF>> ENGINE_RF =
        MENU_TYPES.register("engine_rf", () -> IMenuTypeExtension.create(BCEnergyMenus::createEngineRF));

    public static final DeferredHolder<MenuType<?>, MenuType<ContainerDynamoMJ>> DYNAMO_MJ =
        MENU_TYPES.register("dynamo_mj", () -> IMenuTypeExtension.create(BCEnergyMenus::createDynamoMj));

    /** Wire up the {@link #MENU_TYPES} register, and (client-side only) the screen bindings - call once from
     * {@code BCEnergy}'s constructor, alongside {@code BCEnergyModels.register(modBus)}. */
    public static void register(IEventBus modBus) {
        MENU_TYPES.register(modBus);
        modBus.addListener(BCEnergyMenus::registerScreens);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerEngineStone_BC8.class, ENGINE_STONE);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerEngineIron_BC8.class, ENGINE_IRON);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerEngineRF.class, ENGINE_RF);
        buildcraft.lib.gui.ContainerBC_Neptune.registerType(ContainerDynamoMJ.class, DYNAMO_MJ);
    }

    /** <b>Porting note:</b> vanilla's own {@code MenuScreens.register} is {@code private} in 1.21+ - mods can no
     * longer call it directly. NeoForge's real replacement is this mod-bus event, fired client-side only, which
     * exposes the same {@code register(MenuType, ScreenConstructor)} call vanilla uses internally for its own
     * {@code MenuType} constants. Every {@code GuiXxx} class in this codebase takes only a {@code (Container)}
     * constructor parameter (the 1.12-era shape) - {@code ScreenConstructor} needs {@code (menu, Inventory,
     * Component title)}, so a thin adapter lambda is required at each registration (the {@code Inventory}/{@code
     * Component} are simply discarded, matching how these Gui classes already source their title/inventory
     * access from the container itself). */
    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ENGINE_STONE.get(), (ContainerEngineStone_BC8 menu, Inventory inv, Component title) -> new GuiEngineStone_BC8(menu));
        event.register(ENGINE_IRON.get(), (ContainerEngineIron_BC8 menu, Inventory inv, Component title) -> new GuiEngineIron_BC8(menu));
        event.register(ENGINE_RF.get(), (ContainerEngineRF menu, Inventory inv, Component title) -> new GuiEngineRF(menu));
        event.register(DYNAMO_MJ.get(), (ContainerDynamoMJ menu, Inventory inv, Component title) -> new GuiDynamoMJ(menu));
    }

    private static ContainerEngineStone_BC8 createEngineStone(int windowId, net.minecraft.world.entity.player.Inventory inv,
        net.minecraft.network.RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileEngineStone_BC8 stone)) {
            throw new IllegalStateException("No TileEngineStone_BC8 at " + pos);
        }
        ContainerEngineStone_BC8 c = new ContainerEngineStone_BC8(windowId, inv.player, stone);
        c.setMenuType(ENGINE_STONE.get());
        return c;
    }

    private static ContainerEngineIron_BC8 createEngineIron(int windowId, net.minecraft.world.entity.player.Inventory inv,
        net.minecraft.network.RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileEngineIron_BC8 iron)) {
            throw new IllegalStateException("No TileEngineIron_BC8 at " + pos);
        }
        ContainerEngineIron_BC8 c = new ContainerEngineIron_BC8(windowId, inv.player, iron);
        c.setMenuType(ENGINE_IRON.get());
        return c;
    }

    private static ContainerEngineRF createEngineRF(int windowId, net.minecraft.world.entity.player.Inventory inv,
        net.minecraft.network.RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileEngineRF rf)) {
            throw new IllegalStateException("No TileEngineRF at " + pos);
        }
        ContainerEngineRF c = new ContainerEngineRF(windowId, inv.player, rf);
        c.setMenuType(ENGINE_RF.get());
        return c;
    }

    private static ContainerDynamoMJ createDynamoMj(int windowId, net.minecraft.world.entity.player.Inventory inv,
        net.minecraft.network.RegistryFriendlyByteBuf data) {
        BlockPos pos = data.readBlockPos();
        BlockEntity tile = inv.player.level().getBlockEntity(pos);
        if (!(tile instanceof TileDynamoMJ dynamo)) {
            throw new IllegalStateException("No TileDynamoMJ at " + pos);
        }
        ContainerDynamoMJ c = new ContainerDynamoMJ(windowId, inv.player, dynamo);
        c.setMenuType(DYNAMO_MJ.get());
        return c;
    }
}
