/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/** <b>Porting note:</b> mirrors the already-ported {@code BCEnergyProxy}/{@code BCFactoryProxy}/{@code
 * BCBuildersProxy}. {@code @SidedProxy} (field injection) -&gt; the {@code FMLEnvironment.getDist()} static
 * factory pattern. {@code IGuiHandler} (GUI-ID-based dispatch) was removed entirely in NeoForge; the old {@code
 * getServerGuiElement}/{@code getClientGuiElement} id-&gt;container lookup helpers that used to live here have
 * been removed now that the real replacement is wired in: see {@code BCSiliconGuis#openGui} (uses {@code
 * ServerPlayer#openMenu}) and {@link BCSiliconMenus} (the {@code MenuType}/{@code MenuScreens} registrations).
 * {@code BCSiliconModels.fmlPreInit()} no longer exists - that file's {@code register(IEventBus)}/{@code
 * EntityRenderersEvent} wiring is now called directly from {@code BCSilicon}'s constructor (matching the {@code
 * BCEnergyModels}/{@code BCCoreModels} pattern), not from this proxy. */
public abstract class BCSiliconProxy {
    private static final BCSiliconProxy PROXY = createProxy();

    private static BCSiliconProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCSiliconProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {
    }

    public void fmlInit() {
    }

    public void fmlPostInit() {
    }


    public static class ServerProxy extends BCSiliconProxy {
    }


    public static class ClientProxy extends BCSiliconProxy {

        @Override
        public void fmlPreInit() {
            super.fmlPreInit();
            BCSiliconSprites.fmlPreInit();
        }
    }
}
