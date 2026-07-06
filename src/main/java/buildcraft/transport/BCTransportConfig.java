/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import buildcraft.api.mj.MjAPI;
import buildcraft.api.transport.pipe.EnumPipeColourType;
import buildcraft.api.transport.pipe.PipeApi;
import buildcraft.api.transport.pipe.PipeApi.PowerTransferInfo;
import buildcraft.api.transport.pipe.PipeApi.RedstoneFluxTransferInfo;
import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.config.EnumRestartRequirement;
import buildcraft.lib.misc.MathUtil;

import buildcraft.core.BCCoreConfig;

/** <b>Porting note:</b> mirrors the already-ported {@code BCBuildersConfig}/{@code BCCoreConfig}. Forge 1.12's
 * {@code Configuration}/{@code Property} config system (and the {@code OnConfigChangedEvent}/{@code
 * NeoForge.EVENT_BUS.register} hot-reload wiring, plus the {@code Loader}/{@code LoaderState} "are we in a
 * world yet" check) is gone entirely, replaced by NeoForge's {@code ModConfigSpec} - this builds its own spec
 * (registered via {@code ModLoadingContext}) and hooks into {@code BCCoreConfig}'s shared reload-listener
 * registry ({@code addReloadListener}) instead of subscribing to a per-mod config-changed event and querying
 * the mod-loading state itself. {@code ConfigUtil.setEnumProperty}/{@code parseEnumForConfig} (1.12's manual
 * string-to-enum config parsing) -&gt; the real built-in {@code ModConfigSpec.Builder#defineEnum}/{@code
 * EnumValue<T>}, confirmed via the same pattern already used by {@code BCCoreConfig} for {@code TimeGap}/
 * {@code RenderRotation}/{@code ChunkLoaderLevel}/{@code PowerMode}. {@code Property#setMinValue}-only (no
 * upper bound) -&gt; {@code defineInRange} with an explicit {@code Integer.MAX_VALUE} ceiling, since the modern
 * API always requires both bounds. */
public class BCTransportConfig {
    public enum PowerLossMode {
        LOSSLESS,
        PERCENTAGE,
        ABSOLUTE;

        public static final PowerLossMode DEFAULT = LOSSLESS;
        public static final PowerLossMode[] VALUES = values();
    }

    private static final int MJ_REQ_MILLIBUCKET_MIN = 100;
    private static final int MJ_REQ_ITEM_MIN = 50_000;

    public static long mjPerMillibucket = 1_000;
    public static long mjPerItem = MjAPI.MJ;
    public static int baseFlowRate = 10;
    public static int basePowerRate = 4;
    public static int baseRfRate = 40;
    public static boolean fluidPipeColourBorder;
    public static boolean disableRfPipe;
    public static boolean powerPipeUseOldMjTexture;
    public static PowerLossMode lossMode = PowerLossMode.DEFAULT;

    private static ModConfigSpec.IntValue propMjPerMillibucket;
    private static ModConfigSpec.IntValue propMjPerItem;
    private static ModConfigSpec.IntValue propBaseFlowRate;
    private static ModConfigSpec.IntValue propBasePowerRate;
    private static ModConfigSpec.IntValue propBaseRfRate;
    private static ModConfigSpec.BooleanValue propFluidPipeColourBorder;
    private static ModConfigSpec.BooleanValue propPowerPipeUseOldMjTexture;
    private static ModConfigSpec.BooleanValue propDisableRfPipe;
    private static ModConfigSpec.EnumValue<PowerLossMode> propLossMode;

    // Porting note: see BCCoreConfig's own porting note - reading a ModConfigSpec.ConfigValue synchronously
    // right after registerConfig(...) throws "Cannot get config value before config is loaded"; deferred to
    // ModConfigEvent.Loading/Reloading (mod-bus events) instead.
    public static void preInit(IEventBus modBus) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        propMjPerMillibucket = builder
            .comment("The amount of MJ a single millibucket of fluid is worth when travelling through a fluid pipe.")
            .defineInRange("pipes.mjPerMillibucket", (int) mjPerMillibucket, MJ_REQ_MILLIBUCKET_MIN, Integer.MAX_VALUE);
        propMjPerItem = builder
            .comment("The amount of MJ a single item is worth when travelling through an item pipe.")
            .defineInRange("pipes.mjPerItem", (int) mjPerItem, MJ_REQ_ITEM_MIN, Integer.MAX_VALUE);
        propBaseFlowRate = builder
            .comment("The base number of millibuckets a basic (cobblestone/wooden) fluid pipe can transfer per tick.")
            .defineInRange("pipes.baseFluidRate", baseFlowRate, 1, 40);
        propBasePowerRate = builder
            .comment("The base amount of MJ a basic (cobblestone/wooden) power pipe can transfer per tick.")
            .defineInRange("pipes.basePowerRate", basePowerRate, 1, 40);
        propBaseRfRate = builder
            .comment("The base amount of RF a basic (cobblestone/wooden) RF pipe can transfer per tick.")
            .defineInRange("pipes.baseRfRate", baseRfRate, 10, 4000);
        propDisableRfPipe = builder
            .comment("Should RF pipes be disabled entirely?")
            .define("pipes.disable_rf_pipe", false);
        builder.pop();

        builder.push("display");
        propFluidPipeColourBorder = builder
            .comment("Should fluid pipes show their colour as a border (true) or a translucent tint (false)?")
            .define("pipes.fluidColourIsBorder", true);
        propPowerPipeUseOldMjTexture = builder
            .comment("Should power pipes use the old MJ texture? Only takes effect if RF pipes are disabled.")
            .define("pipes.powerUseOldMjTexture", false);
        builder.pop();

        builder.push("experimental");
        propLossMode = builder
            .comment("How power is lost when travelling through a kinesis (MJ) pipe.")
            .defineEnum("kinesisLossMode", PowerLossMode.DEFAULT);
        builder.pop();

        ModConfigSpec spec = builder.build();
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, spec);

        modBus.addListener((ModConfigEvent.Loading event) -> {
            // These two are GAME-restart-gated and were never re-read by reloadConfig in the original 1.12 code
            // either - read once here, not on every reload.
            disableRfPipe = propDisableRfPipe.get();
            powerPipeUseOldMjTexture = disableRfPipe && propPowerPipeUseOldMjTexture.get();

            reloadConfig(EnumRestartRequirement.WORLD);
        });
        modBus.addListener((ModConfigEvent.Reloading event) -> reloadConfig(EnumRestartRequirement.WORLD));
        BCCoreConfig.addReloadListener(BCTransportConfig::reloadConfig);
    }

    public static void reloadConfig(EnumRestartRequirement restarted) {

        if (EnumRestartRequirement.WORLD.hasBeenRestarted(restarted)) {
            mjPerMillibucket = propMjPerMillibucket.get();
            if (mjPerMillibucket < MJ_REQ_MILLIBUCKET_MIN) {
                mjPerMillibucket = MJ_REQ_MILLIBUCKET_MIN;
            }

            mjPerItem = propMjPerItem.get();
            if (mjPerItem < MJ_REQ_ITEM_MIN) {
                mjPerItem = MJ_REQ_ITEM_MIN;
            }

            baseFlowRate = MathUtil.clamp(propBaseFlowRate.get(), 1, 40);
            basePowerRate = MathUtil.clamp(propBasePowerRate.get(), 1, 40);
            baseRfRate = MathUtil.clamp(propBaseRfRate.get(), 1, 4000);

            fluidPipeColourBorder = propFluidPipeColourBorder.get();
            PipeApi.flowFluids.fallbackColourType =
                fluidPipeColourBorder ? EnumPipeColourType.BORDER_INNER : EnumPipeColourType.TRANSLUCENT;

            lossMode = propLossMode.get();

            fluidTransfer(BCTransportPipes.cobbleFluid, baseFlowRate, 10);
            fluidTransfer(BCTransportPipes.woodFluid, baseFlowRate, 10);

            fluidTransfer(BCTransportPipes.stoneFluid, baseFlowRate * 2, 10);
            fluidTransfer(BCTransportPipes.sandstoneFluid, baseFlowRate * 2, 10);

            fluidTransfer(BCTransportPipes.clayFluid, baseFlowRate * 4, 10);
            fluidTransfer(BCTransportPipes.ironFluid, baseFlowRate * 4, 10);
            fluidTransfer(BCTransportPipes.quartzFluid, baseFlowRate * 4, 10);

            fluidTransfer(BCTransportPipes.diamondFluid, baseFlowRate * 8, 10);
            fluidTransfer(BCTransportPipes.diaWoodFluid, baseFlowRate * 8, 10);
            fluidTransfer(BCTransportPipes.goldFluid, baseFlowRate * 8, 2);
            fluidTransfer(BCTransportPipes.voidFluid, baseFlowRate * 8, 10);

            powerTransfer(BCTransportPipes.cobblePower, basePowerRate, 16, false);
            powerTransfer(BCTransportPipes.stonePower, basePowerRate * 2, 32, false);
            powerTransfer(BCTransportPipes.woodPower, basePowerRate * 4, 128, true);
            powerTransfer(BCTransportPipes.sandstonePower, basePowerRate * 4, 32, false);
            powerTransfer(BCTransportPipes.quartzPower, basePowerRate * 8, 32, false);
            powerTransfer(BCTransportPipes.ironPower, basePowerRate * 8, 32, false);
            powerTransfer(BCTransportPipes.goldPower, basePowerRate * 32, 32, false);
            powerTransfer(BCTransportPipes.diamondPower, basePowerRate * 64, 32, false);
            powerTransfer(BCTransportPipes.diaWoodPower, basePowerRate * 64, 32, true);

            if (!disableRfPipe) {
                rfTransfer(BCTransportPipes.cobbleRf, baseRfRate, false);
                rfTransfer(BCTransportPipes.stoneRf, baseRfRate * 2, false);
                rfTransfer(BCTransportPipes.woodRf, baseRfRate * 4, true);
                rfTransfer(BCTransportPipes.sandstoneRf, baseRfRate * 4, false);
                rfTransfer(BCTransportPipes.quartzRf, baseRfRate * 8, false);
                rfTransfer(BCTransportPipes.ironRf, baseRfRate * 8, false);
                rfTransfer(BCTransportPipes.goldRf, baseRfRate * 32, false);
                rfTransfer(BCTransportPipes.diamondRf, baseRfRate * 64, false);
                rfTransfer(BCTransportPipes.diaWoodRf, baseRfRate * 64, true);
            }
        }
    }

    private static void fluidTransfer(PipeDefinition def, int rate, int delay) {
        PipeApi.fluidTransferData.put(def, new PipeApi.FluidTransferInfo(rate, delay));
    }

    private static void powerTransfer(PipeDefinition def, int transferMultiplier, int resistanceDivisor, boolean recv) {
        long transfer = MjAPI.MJ * transferMultiplier;
        long resistance = MjAPI.MJ / resistanceDivisor;
        PipeApi.powerTransferData.put(def, PowerTransferInfo.createFromResistance(transfer, resistance, recv));
    }

    private static void rfTransfer(PipeDefinition def, int maxTransfer, boolean recv) {
        PipeApi.rfTransferData.put(def, new RedstoneFluxTransferInfo(maxTransfer, recv));
    }
}
