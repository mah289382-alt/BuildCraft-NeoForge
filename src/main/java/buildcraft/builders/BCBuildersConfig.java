/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import buildcraft.lib.config.EnumRestartRequirement;
import buildcraft.lib.misc.MathUtil;

import buildcraft.core.BCCoreConfig;

public class BCBuildersConfig {
    /** Blueprints that save larger than this are stored externally, smaller ones are stored directly in the item. */
    public static int bptStoreExternalThreshold = 20_000;

    /** The minimum height that all quarry frames must be. */
    public static int quarryFrameMinHeight = 4;

    /** If true then the frame will move with the drill in both axis, if false then only 1 axis will follow the
     * drill. */
    public static boolean quarryFrameMoveBoth;

    public static int quarryMaxTasksPerTick = 4;
    public static int quarryTaskPowerDivisor = 2;
    public static double quarryMaxFrameMoveSpeed = 0;
    public static double quarryMaxBlockMineRate = 0;

    /** Client-side config to enable stencils-based drawing for the architect table. */
    public static boolean enableStencil = true;

    private static ModConfigSpec.IntValue propBptStoreExternalThreshold;
    private static ModConfigSpec.IntValue propQuarryFrameMinHeight;
    private static ModConfigSpec.BooleanValue propQuarryFrameMoveBoth;
    private static ModConfigSpec.IntValue propQuarryMaxTasksPerTick;
    private static ModConfigSpec.IntValue propQuarryPowerDivisor;
    private static ModConfigSpec.DoubleValue propQuarryMaxFrameSpeed;
    private static ModConfigSpec.DoubleValue propQuarryMaxBlockMineRate;
    private static ModConfigSpec.BooleanValue propEnableStencil;

    static ModConfigSpec.BooleanValue internalStencilCrashTest;

    public static ModConfigSpec SPEC;

    // Porting note: see BCCoreConfig's own porting note - reading a ModConfigSpec.ConfigValue synchronously
    // right after registerConfig(...) throws "Cannot get config value before config is loaded"; deferred to
    // ModConfigEvent.Loading/Reloading (mod-bus events) instead.
    public static void preInit(IEventBus modBus) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        propBptStoreExternalThreshold = builder
            .comment("Blueprints that save larger than this are stored externally; smaller ones are stored in the item.")
            .defineInRange("bptStoreExternalThreshold", 20_000, 0, Integer.MAX_VALUE);
        propQuarryFrameMinHeight = builder
            .comment("The minimum height that all quarry frames must be. A value of 1 will look strange when it drills the uppermost layer.")
            .defineInRange("quarryFrameMinHeight", 4, 1, Integer.MAX_VALUE);
        propQuarryMaxTasksPerTick = builder
            .comment("The maximum number of tasks that the quarry will do per tick. (Where a task is either breaking a block, or moving the frame)")
            .defineInRange("quarryMaxTasksPerTick", 4, 1, 20);
        propQuarryPowerDivisor = builder
            .comment("1 divided by this value is added to the power cost for each additional task done per tick. A value of 0 disables this behaviour.")
            .defineInRange("quarryPowerDivisor", 2, 0, 100);
        propQuarryMaxFrameSpeed = builder
            .comment("The maximum number of blocks that a quarry is allowed to move, per second. A value of 0 means no limit.")
            .defineInRange("quarryMaxFrameSpeed", 0.0, 0.0, 5120.0);
        propQuarryMaxBlockMineRate = builder
            .comment("The maximum number of blocks that the quarry is allowed to mine each second. A value of 0 means no limit, and a value of 0.5 will mine up to half a block per second.")
            .defineInRange("quarryMaxBlockMineRate", 0.0, 0.0, 1000.0);
        builder.pop();

        builder.push("display");
        propQuarryFrameMoveBoth = builder
            .comment("If true then the quarry frame will move with both of its axis rather than just one.")
            .define("quarryFrameMoveBoth", false);
        propEnableStencil = builder
            .comment("If true then the architect table will correctly hide its translucent parts behind surrounding terrain.")
            .define("enableStencil", true);
        builder.pop();

        builder.push("internal");
        internalStencilCrashTest = builder
            .comment("Use display.enableStencil instead of this!")
            .define("force_disable_stencil", false);
        builder.pop();

        SPEC = builder.build();

        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, SPEC);

        modBus.addListener((ModConfigEvent.Loading event) -> reloadConfig(EnumRestartRequirement.GAME));
        modBus.addListener((ModConfigEvent.Reloading event) -> reloadConfig(EnumRestartRequirement.GAME));
        BCCoreConfig.addReloadListener(BCBuildersConfig::reloadConfig);
    }

    public static void reloadConfig(EnumRestartRequirement restarted) {
        bptStoreExternalThreshold = propBptStoreExternalThreshold.get();
        quarryFrameMinHeight = propQuarryFrameMinHeight.get();
        quarryFrameMoveBoth = propQuarryFrameMoveBoth.get();
        enableStencil = propEnableStencil.get();
        quarryMaxTasksPerTick = MathUtil.clamp(propQuarryMaxTasksPerTick.get(), 0, 20);
        quarryTaskPowerDivisor = MathUtil.clamp(propQuarryPowerDivisor.get(), 0, 100);
        quarryMaxFrameMoveSpeed = MathUtil.clamp(propQuarryMaxFrameSpeed.get(), 0.0, 5120.0);
        quarryMaxBlockMineRate = MathUtil.clamp(propQuarryMaxBlockMineRate.get(), 0.0, 1000.0);
    }
}
