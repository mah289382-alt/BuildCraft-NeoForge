/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import buildcraft.energy.event.ChristmasHandler;

/** <b>Porting note:</b> {@code @SidedProxy} (field injection) -&gt; the {@code FMLEnvironment.getDist()} static
 * factory pattern already established by {@code BCCoreProxy}. {@code IGuiHandler} (GUI-ID-based dispatch) was
 * removed entirely in NeoForge; the old {@code getServerGuiElement}/{@code getClientGuiElement} id-&gt;container
 * lookup helpers that used to live here have been removed now that the real replacement is wired in: see {@code
 * BCEnergyGuis#openGUI} (uses {@code ServerPlayer#openMenu(MenuProvider, BlockPos)}) and {@link BCEnergyMenus}
 * (the {@code MenuType}/{@code MenuScreens} registrations). {@code ClientRegistry.bindTileEntitySpecialRenderer}
 * (removed) -&gt; the modern equivalent, {@code EntityRenderersEvent.RegisterRenderers} (the same pattern already
 * established by {@code BCCoreModels}/{@code BCFactoryModels}), is now wired up in {@code
 * BCEnergyModels#register(IEventBus)}, called from {@code BCEnergy}'s constructor - registration belongs there,
 * not in this proxy's {@code fmlInit} lifecycle hook, so there's nothing left for {@code ClientProxy} to do for
 * rendering or GUI dispatch. */
public abstract class BCEnergyProxy {
    private static final BCEnergyProxy PROXY = createProxy();

    private static BCEnergyProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCEnergyProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {}

    public void fmlInit() {}

    public void fmlPostInit() {}


    public static class ServerProxy extends BCEnergyProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            ChristmasHandler.fmlPreInitDedicatedServer();
        }
    }


    public static class ClientProxy extends BCEnergyProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            ChristmasHandler.fmlPreInitClient();
            // BCEnergyModels' renderer registration, BCEnergySprites' fluid-recolour sprite-source
            // registration, and BCEnergyMenus' MenuType/MenuScreens registration are all wired up via their
            // own register(modBus) calls from BCEnergy's constructor - nothing left to do here for any of them.
        }
    }
}
