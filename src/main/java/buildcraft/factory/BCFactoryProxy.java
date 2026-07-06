/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Sided proxy for BCFactory.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code @SidedProxy} removed — replaced by {@link FMLEnvironment#getDist()} ternary.</li>
 *   <li>{@code IGuiHandler} removed — GUI opening now uses {@code MenuType} / {@code AbstractContainerMenu}.
 *       {@code getServerGuiElement}/{@code getClientGuiElement} are gone; see {@code BCFactoryGuis}.</li>
 *   <li>{@code BCFactoryModels.fmlPreInit()} and {@code BCFactoryModels.fmlInit()} removed —
 *       model/renderer registration is now event-driven via {@code BCFactoryModels.register(modBus)}.</li>
 * </ul>
 */
public abstract class BCFactoryProxy {

    private static final BCFactoryProxy PROXY = createProxy();

    private static BCFactoryProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCFactoryProxy getProxy() {
        return PROXY;
    }

    public void fmlPreInit() {}

    public void fmlInit() {}

    public void fmlPostInit() {}

    public static class ServerProxy extends BCFactoryProxy {
    }


    public static class ClientProxy extends BCFactoryProxy {
        // Block entity renderers (MiningWell/Pump/Tank/Distiller/HeatExchange) are registered in
        // BCFactoryModels via EntityRenderersEvent.RegisterRenderers, not here.
    }
}
