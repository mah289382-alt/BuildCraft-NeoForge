/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core;

import java.util.List;

import net.minecraft.world.level.Level;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

import buildcraft.lib.client.render.DetachedRenderer;
import buildcraft.lib.client.render.DetachedRenderer.RenderMatrixType;

import buildcraft.core.client.RenderTickListener;
import buildcraft.core.client.render.RenderVolumeBoxes;
import buildcraft.core.list.ListTooltipHandler;
import buildcraft.core.marker.volume.ClientVolumeBoxes;
import buildcraft.core.marker.volume.VolumeBox;
import buildcraft.core.marker.volume.WorldSavedDataVolumeBoxes;

public abstract class BCCoreProxy {

    private static final BCCoreProxy PROXY = createProxy();

    private static BCCoreProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCCoreProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.CORE,
            buildcraft.core.marker.volume.MessageVolumeBoxes.class);
    }

    public void fmlInit() {}

    public void fmlPostInit() {}

    public List<VolumeBox> getVolumeBoxes(Level world) {
        return WorldSavedDataVolumeBoxes.get(world).volumeBoxes;
    }

    public static class ServerProxy extends BCCoreProxy {
    }


    public static class ClientProxy extends BCCoreProxy {
        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            BCCoreSprites.fmlPreInit();
            DetachedRenderer.INSTANCE.addRenderer(RenderMatrixType.FROM_WORLD_ORIGIN, RenderVolumeBoxes.INSTANCE);
            NeoForge.EVENT_BUS.register(ListTooltipHandler.INSTANCE);
            buildcraft.lib.net.MessageManager.setHandler(buildcraft.core.marker.volume.MessageVolumeBoxes.class,
                buildcraft.core.marker.volume.MessageVolumeBoxes.HANDLER);
        }

        @Override
        public void fmlInit() {
            super.fmlInit();
            NeoForge.EVENT_BUS.register(RenderTickListener.class);
        }

        @Override
        public List<VolumeBox> getVolumeBoxes(Level world) {
            return world.isClientSide() ? ClientVolumeBoxes.INSTANCE.volumeBoxes : super.getVolumeBoxes(world);
        }
    }
}
