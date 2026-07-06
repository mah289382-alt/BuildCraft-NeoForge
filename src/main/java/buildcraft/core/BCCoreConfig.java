/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.core;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import buildcraft.api.mj.MjAPI;
import buildcraft.api.mj.MjRfConversion;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.BCLibConfig.ChunkLoaderLevel;
import buildcraft.lib.BCLibConfig.PowerMode;
import buildcraft.lib.BCLibConfig.RenderRotation;
import buildcraft.lib.BCLibConfig.TimeGap;
import buildcraft.lib.config.EnumRestartRequirement;
import buildcraft.lib.config.FileConfigManager;
import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.registry.RegistryConfig;

public class BCCoreConfig {
    private static final List<Consumer<EnumRestartRequirement>> reloadListeners = new ArrayList<>();

    public static File configFolder;

    public static FileConfigManager detailedConfigManager;

    public static boolean worldGen;
    public static boolean worldGenWaterSpring;
    public static boolean minePlayerProtected;
    public static boolean hidePower;
    public static boolean hideFluid;
    public static boolean pumpsConsumeWater;
    public static int markerMaxDistance;
    public static int pumpMaxDistance;
    public static int networkUpdateRate = 10;
    public static int maxGuideSearchResults = 1200;
    public static double miningMultiplier = 1;
    public static int miningMaxDepth;

    private static ModConfigSpec.BooleanValue propColourBlindMode;
    private static ModConfigSpec.BooleanValue propWorldGen;
    private static ModConfigSpec.BooleanValue propWorldGenWaterSpring;
    private static ModConfigSpec.BooleanValue propMinePlayerProtected;
    private static ModConfigSpec.BooleanValue propUseColouredLabels;
    private static ModConfigSpec.BooleanValue propUseHighContrastColouredLabels;
    private static ModConfigSpec.BooleanValue propHidePower;
    private static ModConfigSpec.BooleanValue propHideFluid;
    private static ModConfigSpec.BooleanValue propGuideBookEnableDetail;
    private static ModConfigSpec.IntValue propGuideItemSearchLimit;
    private static ModConfigSpec.BooleanValue propUseBucketsStatic;
    private static ModConfigSpec.BooleanValue propUseBucketsFlow;
    private static ModConfigSpec.BooleanValue propUseLongLocalizedName;
    private static ModConfigSpec.EnumValue<TimeGap> propDisplayTimeGap;
    private static ModConfigSpec.BooleanValue propUseSwappableSprites;
    private static ModConfigSpec.BooleanValue propEnableAnimatedSprites;
    private static ModConfigSpec.IntValue propMaxGuideSearchResults;
    private static ModConfigSpec.EnumValue<RenderRotation> propItemRenderRotation;
    private static ModConfigSpec.EnumValue<ChunkLoaderLevel> propChunkLoadLevel;
    private static ModConfigSpec.IntValue propItemLifespan;
    private static ModConfigSpec.BooleanValue propPumpsConsumeWater;
    private static ModConfigSpec.IntValue propMarkerMaxDistance;
    private static ModConfigSpec.IntValue propPumpMaxDistance;
    private static ModConfigSpec.IntValue propNetworkUpdateRate;
    private static ModConfigSpec.DoubleValue propMiningMultiplier;
    private static ModConfigSpec.IntValue propMiningMaxDepth;
    private static ModConfigSpec.DoubleValue propMjPerRf;
    private static ModConfigSpec.EnumValue<PowerMode> propPowerMode;

    public static ModConfigSpec SPEC;

    // Porting note: ModConfigSpec.ConfigValue#get() throws "Cannot get config value before config is loaded"
    // if called synchronously right after registerConfig(...) - registering only schedules the config to be
    // read from disk; the actual values aren't available until FML fires ModConfigEvent.Loading (a mod-bus
    // event - confirmed via the already-established net.neoforged.fml.event.config.ModConfigEvent import in
    // RegistryConfig#onConfigLoad). reloadConfig's initial call is deferred to that event instead of running
    // immediately here.
    public static void preInit(File cfgFolder, IEventBus modBus) {
        configFolder = cfgFolder;
        RegistryConfig.setRegistryConfig(BCCore.MODID, new File(cfgFolder, "objects.cfg"));
        BCLibConfig.guiConfigFile = new File(cfgFolder, "gui.json");

        detailedConfigManager = new FileConfigManager(
            " The buildcraft detailed configuration file. This contains a lot of miscellaneous options that have no "
                + "affect on gameplay.\n You should refer to the BC source code for a detailed description of what these do."
                + "\n This file will be overwritten every time that buildcraft starts, so don't change anything other than the values.");
        detailedConfigManager.setConfigFile(new File(cfgFolder, "detailed.properties"));

        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("display");
        propColourBlindMode = builder.comment("Should I enable colorblind mode?").define("colorBlindMode", false);
        propUseColouredLabels = builder.comment("Should colours be displayed as their own (or a similar) colour in tooltips?").define("useColouredLabels", true);
        propUseHighContrastColouredLabels = builder.comment("Should colours displayed in tooltips use higher-contrast colours?").define("useHighContrastColouredLabels", false);
        propHidePower = builder.comment("Should all power values (MJ, MJ/t) be hidden?").define("hidePowerValues", false);
        propHideFluid = builder.comment("Should all fluid values (Buckets, mB, mB/t) be hidden?").define("hideFluidValues", false);
        propGuideBookEnableDetail = builder.define("guideBookEnableDetail", false);
        propUseBucketsStatic = builder.comment("Should static fluid values be displayed in terms of buckets rather than thousandths of a bucket? (B vs mB)").define("useBucketsStatic", true);
        propUseBucketsFlow = builder.comment("Should flowing fluid values be displayed in terms of buckets per second rather than thousandths of a bucket per tick? (B/s vs mB/t)").define("useBucketsFlow", true);
        propUseLongLocalizedName = builder.comment("Should localised strings be displayed in long or short form (10 mB / t vs 10 milli buckets per tick").define("useLongLocalizedName", true);
        propDisplayTimeGap = builder.comment("Should localised strings be displayed in terms of seconds (1 MJ/s) or ticks (20 MJ/t)").defineEnum("timeGap", TimeGap.SECONDS);
        propUseSwappableSprites = builder.comment("Disable this if you get texture errors with optifine. Disables some texture switching functionality when changing config options such as colour blind mode.").define("useSwappableSprites", true);
        propItemRenderRotation = builder.comment("The rotation that items use when travelling through pipes.").defineEnum("itemRenderRotation", RenderRotation.ENABLED);
        builder.pop();

        builder.push("worldgen");
        propWorldGen = builder.comment("Should BuildCraft generate anything in the world?").define("enable", true);
        propWorldGenWaterSpring = builder.comment("Should BuildCraft generate water springs?").define("generateWaterSprings", true);
        builder.pop();

        builder.push("performance");
        propGuideItemSearchLimit = builder.comment("The maximum number of items that the guide book will index.").defineInRange("guideItemSearchLimit", 10_000, 1_500, 5_000_000);
        propEnableAnimatedSprites = builder.comment("Disable this if you get sub-standard framerates due to buildcraft's ~60 sprites animating every frame.").define("enableAnimatedSprites", true);
        propMaxGuideSearchResults = builder.comment("The maximum number of search results to display in the guide book.").defineInRange("maxGuideSearchResults", 1200, 500, 5000);
        builder.pop();

        builder.push("general");
        propMinePlayerProtected = builder.comment("Should BuildCraft miners be allowed to break blocks using player-specific protection?").define("miningBreaksPlayerProtectedBlocks", false);
        propChunkLoadLevel = builder.comment("").defineEnum("chunkLoadLevel", ChunkLoaderLevel.SELF_TILES);
        propItemLifespan = builder.comment("How long, in seconds, should items stay on the ground? (Vanilla = 300, default = 60)").defineInRange("itemLifespan", 60, 5, 600);
        propPumpsConsumeWater = builder.comment("Should pumps consume water? Enabling this will disable minor optimisations, but work properly with finite water mods.").define("pumpsConsumeWater", false);
        propMarkerMaxDistance = builder.comment("How far, in minecraft blocks, should markers (volume and path) reach?").defineInRange("markerMaxDistance", 64, 16, 256);
        propPumpMaxDistance = builder.comment("How far, in minecraft blocks, should pumps reach in fluids?").defineInRange("pumpMaxDistance", 64, 16, 128);
        propNetworkUpdateRate = builder.comment("How often, in ticks, should network update packets be sent? Increasing this might help network performance.").defineInRange("updateFactor", networkUpdateRate, 1, 100);
        propMiningMultiplier = builder.comment("How much power should be required for all mining machines?").defineInRange("miningMultiplier", 1.0, 1.0, 200.0);
        propMiningMaxDepth = builder.comment("How much further down can miners (like the quarry or the mining well) dig?").defineInRange("miningMaxDepth", 512, 32, 4096);
        propMjPerRf = builder.comment("The MJ to RF conversion constant (how much MJ is needed per 1 RF)")
            .defineInRange("mjPerRf",
                MjRfConversion.DEFAULT_MJ_PER_RF / (double) MjAPI.MJ,
                MjRfConversion.MIN_MJ_PER_RF / (double) MjAPI.MJ,
                MjRfConversion.MAX_MJ_PER_RF / (double) MjAPI.MJ);
        propPowerMode = builder.comment(
            "Controls how BuildCraft handles Power."
                + "\n'MJ_ONLY' - the default, all buildcraft machines only accept or generate MJ."
                + "\n'MJ_AUTOCONVERT_RF' - buildcraft machines accept MJ or RF, and generate MJ and self-convert to RF."
                + "\n'DISPLAY_RF' - identical to 'MJ_AUTOCONVERT_RF', but also displays MJ as RF.")
            .defineEnum("powerMode", PowerMode.MJ_ONLY);
        builder.pop();

        SPEC = builder.build();

        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, SPEC);

        modBus.addListener((ModConfigEvent.Loading event) -> reloadConfig(EnumRestartRequirement.GAME));
        modBus.addListener((ModConfigEvent.Reloading event) -> reloadConfig(EnumRestartRequirement.GAME));
        addReloadListener(BCCoreConfig::reloadConfig);
    }

    public static void addReloadListener(Consumer<EnumRestartRequirement> listener) {
        reloadListeners.add(listener);
    }

    public static void postInit() {
        saveConfigs();
    }

    public static void saveConfigs() {
        // ModConfigSpec auto-saves on change; no manual save needed
    }

    public static void reloadConfig(EnumRestartRequirement restarted) {
        minePlayerProtected = propMinePlayerProtected.get();
        BCLibConfig.useColouredLabels = propUseColouredLabels.get();
        BCLibConfig.useHighContrastLabelColours = propUseHighContrastColouredLabels.get();
        hidePower = propHidePower.get();
        hideFluid = propHideFluid.get();
        BCLibConfig.guideShowDetail = propGuideBookEnableDetail.get();
        BCLibConfig.guideItemSearchLimit = MathUtil.clamp(propGuideItemSearchLimit.get(), 1_500, 5_000_000);
        BCLibConfig.useBucketsStatic = propUseBucketsStatic.get();
        BCLibConfig.useBucketsFlow = propUseBucketsFlow.get();
        BCLibConfig.useLongLocalizedName = propUseLongLocalizedName.get();
        BCLibConfig.itemLifespan = propItemLifespan.get();
        pumpsConsumeWater = propPumpsConsumeWater.get();
        markerMaxDistance = propMarkerMaxDistance.get();
        pumpMaxDistance = propPumpMaxDistance.get();
        BCLibConfig.colourBlindMode = propColourBlindMode.get();
        BCLibConfig.displayTimeGap = propDisplayTimeGap.get();
        BCLibConfig.rotateTravelingItems = propItemRenderRotation.get();
        BCLibConfig.enableAnimatedSprites = propEnableAnimatedSprites.get();
        networkUpdateRate = propNetworkUpdateRate.get();
        maxGuideSearchResults = propMaxGuideSearchResults.get();
        miningMultiplier = MathUtil.clamp(propMiningMultiplier.get(), 1.0, 200.0);
        miningMaxDepth = propMiningMaxDepth.get();

        if (EnumRestartRequirement.WORLD.hasBeenRestarted(restarted)) {
            BCLibConfig.chunkLoadingLevel = propChunkLoadLevel.get();

            if (EnumRestartRequirement.GAME.hasBeenRestarted(restarted)) {
                worldGen = propWorldGen.get();
                worldGenWaterSpring = propWorldGenWaterSpring.get();
                BCLibConfig.useSwappableSprites = propUseSwappableSprites.get();
                BCLibConfig.mjRfConversion = MjRfConversion.createParsed(propMjPerRf.get());
                BCLibConfig.powerMode = propPowerMode.get();
            }
        }
        BCLibConfig.refreshConfigs();
    }
}
