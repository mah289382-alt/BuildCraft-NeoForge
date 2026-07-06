/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.builders;

import net.neoforged.fml.loading.FMLEnvironment;

import buildcraft.api.BCModules;

import buildcraft.lib.client.render.DetachedRenderer;
import buildcraft.lib.net.MessageManager;

import buildcraft.builders.client.render.RenderArchitectTables;
import buildcraft.builders.snapshot.MessageSnapshotRequest;
import buildcraft.builders.snapshot.MessageSnapshotResponse;

/** <b>Porting note:</b> {@code IGuiHandler} (GUI-ID-based dispatch) was removed entirely in NeoForge; the old
 * {@code getServerGuiElement}/{@code getClientGuiElement} id-&gt;container lookup helpers that used to live here
 * have been removed now that the real replacement is wired in: see {@code BCBuildersGuis#openGUI} (uses {@code
 * ServerPlayer#openMenu(MenuProvider, BlockPos)}) and {@link BCBuildersMenus} (the {@code MenuType}/{@code
 * MenuScreens} registrations) - mirrors the already-ported {@code BCEnergyProxy}/{@code BCFactoryProxy}. */
public abstract class BCBuildersProxy {
    private static BCBuildersProxy proxy;

    public static BCBuildersProxy getProxy() {
        if (proxy == null) {
            proxy = FMLEnvironment.getDist().isClient() ? new ClientProxy() : new ServerProxy();
        }
        return proxy;
    }

    public void fmlPreInit() {
        MessageManager.registerMessageClass(BCModules.BUILDERS, MessageSnapshotRequest.class, MessageSnapshotRequest.HANDLER);
        MessageManager.registerMessageClass(BCModules.BUILDERS, MessageSnapshotResponse.class, MessageSnapshotResponse.HANDLER);
    }

    public void fmlInit() {
    }

    public void fmlPostInit() {
    }

    public static class ServerProxy extends BCBuildersProxy {
    }


    public static class ClientProxy extends BCBuildersProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            // Stencil buffer masking is gone in MC 1.21's core GL profile; the scan overlay (RenderArchitectTables)
            // is drawn translucent without it instead - see the porting note on that class.
            BCBuildersSprites.fmlPreInit();
        }

        @Override
        public void fmlInit() {
            super.fmlInit();
            // Block entity renderers (Architect/Builder/Filler/Quarry) are registered in BCBuildersModels via
            // EntityRenderersEvent.RegisterRenderers, since that event must be listened to on the mod event bus
            // rather than called directly.
            DetachedRenderer.INSTANCE.addRenderer(DetachedRenderer.RenderMatrixType.FROM_WORLD_ORIGIN,
                RenderArchitectTables.INSTANCE);
        }
    }
}
