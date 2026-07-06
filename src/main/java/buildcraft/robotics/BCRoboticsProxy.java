/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.robotics;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import buildcraft.api.BCModules;

import buildcraft.lib.net.MessageManager;

import buildcraft.robotics.zone.MessageZoneMapRequest;
import buildcraft.robotics.zone.MessageZoneMapResponse;

/** <b>Porting note:</b> mirrors the already-ported {@code BCEnergyProxy}. {@code @SidedProxy} (field injection)
 * -&gt; the {@code FMLEnvironment.getDist()} static factory pattern. {@code IGuiHandler} (GUI-ID-based dispatch)
 * was removed entirely in NeoForge; the old {@code getServerGuiElement}/{@code getClientGuiElement} id-&gt;
 * container lookup helpers that used to live here (and that, after the port, called {@code ContainerZonePlanner}'s
 * constructor with the wrong/stale argument count - it now takes a windowId too) have been removed and replaced
 * with the real modern equivalent, {@link BCRoboticsGuis}/{@link BCRoboticsMenus} (a {@code
 * ServerPlayer#openMenu(MenuProvider, BlockPos)}-based {@code MenuType}/{@code MenuScreens} pair, mirroring
 * {@code BCEnergyGuis}/{@code BCEnergyMenus} exactly) - matching the same conclusion already reached for {@code
 * BCEnergyProxy}/{@code BCBuildersProxy}/{@code BCFactoryProxy}/{@code BCSiliconProxy}/{@code BCTransportProxy}.
 * {@code MessageManager.registerMessageClass}/{@code setHandler} dropped their {@code Side} parameter (the
 * established calling convention, confirmed against the already-ported {@code BCBuildersProxy}).
 * {@code ClientRegistry.bindTileEntitySpecialRenderer} (removed) needs the same modern replacement already
 * established for other modules - a {@code BCRoboticsModels.register(IEventBus)} call (using {@code
 * EntityRenderersEvent.RegisterRenderers}) wired from {@code BCRobotics}'s constructor - tracked separately,
 * since that file doesn't exist yet in this module and creating it is its own task. */
public abstract class BCRoboticsProxy {
    private static final BCRoboticsProxy PROXY = createProxy();

    private static BCRoboticsProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCRoboticsProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {
        MessageManager.registerMessageClass(BCModules.ROBOTICS, MessageZoneMapRequest.class, MessageZoneMapRequest.HANDLER);
        MessageManager.registerMessageClass(BCModules.ROBOTICS, MessageZoneMapResponse.class);
    }

    public void fmlInit() {
    }

    public void fmlPostInit() {
    }


    public static class ServerProxy extends BCRoboticsProxy {
    }


    public static class ClientProxy extends BCRoboticsProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            MessageManager.setHandler(MessageZoneMapResponse.class, MessageZoneMapResponse.HANDLER);
        }

        @Override
        public void fmlInit() {
            super.fmlInit();
            // RenderZonePlanner registration needs the same modern replacement already established for other
            // modules - a BCRoboticsModels.register(IEventBus) call wired from BCRobotics's constructor, see
            // class javadoc.
        }
    }
}
