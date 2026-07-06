/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import buildcraft.api.BCModules;
import buildcraft.api.transport.pipe.PipeApiClient;

import buildcraft.lib.net.MessageManager;

import buildcraft.transport.client.PipeRegistryClient;
import buildcraft.transport.client.render.PipeWireRenderer;
import buildcraft.transport.net.MessageMultiPipeItem;
import buildcraft.transport.wire.MessageWireSystems;
import buildcraft.transport.wire.MessageWireSystemsPowered;

/** <b>Porting note:</b> mirrors the already-ported {@code BCEnergyProxy}/{@code BCFactoryProxy}/{@code
 * BCSiliconProxy}/{@code BCBuildersProxy}. {@code @SidedProxy} (field injection) -&gt; the {@code
 * FMLEnvironment.getDist()} static factory pattern. {@code IGuiHandler} (GUI-ID-based dispatch) was removed
 * entirely in NeoForge; the old {@code getServerGuiElement}/{@code getClientGuiElement} id-&gt;container lookup
 * helpers that used to live here have been removed now that the real replacement is wired in: see {@code
 * BCTransportGuis#openGui} (uses {@code ServerPlayer#openMenu(MenuProvider, BlockPos)}) and {@link
 * BCTransportMenus} (the {@code MenuType}/{@code MenuScreens} registrations). {@code
 * MessageManager.registerMessageClass}'s real signature takes an {@code IMessageHandler}, not a {@code Side}, as
 * its optional 3rd arg - the common (both-sides) registration here has no handler yet (that's set up separately,
 * client-only, just below), so it uses the 2-arg form instead (confirmed against the already-ported {@code
 * BCRoboticsProxy}'s identical "register without a handler" call). {@code MessageManager.setHandler} similarly
 * dropped its {@code Side} parameter. {@code BCTransportModels.fmlPreInit()} no longer exists - that file's
 * {@code register(IEventBus)}/{@code RegisterColorHandlersEvent} wiring is now called directly from {@code
 * BCTransport}'s constructor (matching the {@code BCSiliconModels}/{@code BCEnergyModels} pattern), not from
 * this proxy. Likewise {@code BCTransportSprites.fmlPreInit()} now needs an {@code IEventBus} (its
 * texture-stitch/model-bake listeners moved to the mod bus, see its own class javadoc) - called directly from
 * {@code BCTransport}'s constructor instead of from here, for the same reason. */
public abstract class BCTransportProxy {
    private static final BCTransportProxy PROXY = createProxy();

    private static BCTransportProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCTransportProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {
        MessageManager.registerMessageClass(BCModules.TRANSPORT, MessageWireSystems.class);
        MessageManager.registerMessageClass(BCModules.TRANSPORT, MessageWireSystemsPowered.class);
        MessageManager.registerMessageClass(BCModules.TRANSPORT, MessageMultiPipeItem.class);
    }

    public void fmlInit() {
    }

    public void fmlPostInit() {
    }


    public static class ServerProxy extends BCTransportProxy {
    }


    public static class ClientProxy extends BCTransportProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            PipeApiClient.registry = PipeRegistryClient.INSTANCE;
            PipeWireRenderer.init();

            MessageManager.setHandler(MessageWireSystems.class, MessageWireSystems.HANDLER);
            MessageManager.setHandler(MessageWireSystemsPowered.class, MessageWireSystemsPowered.HANDLER);
            MessageManager.setHandler(MessageMultiPipeItem.class, MessageMultiPipeItem.HANDLER);
        }
    }
}
