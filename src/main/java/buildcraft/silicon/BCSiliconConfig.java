/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import buildcraft.lib.config.EnumRestartRequirement;

import buildcraft.core.BCCoreConfig;

/** <b>Porting note:</b> templated off the already-ported {@code BCBuildersConfig}/{@code BCCoreConfig}. Forge
 * 1.12's {@code Configuration}/{@code Property} config system (and the {@code OnConfigChangedEvent}/
 * {@code NeoForge.EVENT_BUS.register} hot-reload wiring) is gone entirely, replaced by NeoForge's
 * {@code ModConfigSpec} - this builds its own small spec (registered via {@code ModLoadingContext}) and hooks
 * into {@code BCCoreConfig}'s shared reload-listener registry ({@code addReloadListener}) instead of subscribing
 * to a per-mod config-changed event itself. */
public class BCSiliconConfig {

    public static boolean renderLaserBeams = true;

    private static ModConfigSpec.BooleanValue propRenderLaserBeams;

    // Porting note: see BCCoreConfig's own porting note - reading a ModConfigSpec.ConfigValue synchronously
    // right after registerConfig(...) throws "Cannot get config value before config is loaded"; deferred to
    // ModConfigEvent.Loading/Reloading (mod-bus events) instead.
    public static void preInit(IEventBus modBus) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("display");
        propRenderLaserBeams = builder
            .comment("When false laser beams will not be visible while transmitting power without wearing Goggles")
            .define("renderLaserBeams", true);
        builder.pop();

        ModConfigSpec spec = builder.build();
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, spec);

        modBus.addListener((ModConfigEvent.Loading event) -> reloadConfig(EnumRestartRequirement.NONE));
        modBus.addListener((ModConfigEvent.Reloading event) -> reloadConfig(EnumRestartRequirement.NONE));
        BCCoreConfig.addReloadListener(BCSiliconConfig::reloadConfig);
    }

    public static void reloadConfig(EnumRestartRequirement restarted) {
        renderLaserBeams = propRenderLaserBeams.get();
    }
}
