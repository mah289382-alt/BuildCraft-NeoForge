package buildcraft.energy;

import buildcraft.api.core.BCLog;

import buildcraft.core.BCCoreConfig;
import buildcraft.energy.generation.OilGenerator;

/** <b>Porting note:</b> the original 1.12 oil-biome system (deleted: {@code BiomeOilOcean}, {@code
 * BiomeOilDesert}, {@code BiomeInitializer}, {@code GenLayerAddOilOcean}, {@code GenLayerAddOilDesert}, {@code
 * GenLayerBiomeReplacer}) directly subclassed {@code Biome} and spliced custom biomes into the world via the
 * pre-1.13 {@code GenLayer} pipeline - both the direct-subclass {@code Biome} system and {@code GenLayer} were
 * removed entirely in 1.13+ (biomes are data-driven now; there is no in-code replacement). This machinery turned
 * out to be unnecessary to keep: {@link OilGenerator#getStructures(net.minecraft.world.level.Level, int, int)}
 * never actually queries
 * {@code BiomeOilOcean}/{@code BiomeOilDesert} - it scales oil-generation odds purely off whichever real biome is
 * already present, via the config-driven {@code BCEnergyConfig.excludedBiomes}/{@code surfaceDepositBiomes}/
 * {@code excessiveBiomes} {@code Set<Identifier>}s (already ported, no custom biome required). {@code
 * BiomeDictionary} (1.12 Forge biome-tagging) has no runtime API replacement either - its modern equivalent
 * (vanilla {@code BiomeTags}) is a datapack-tag concept, not something assignable in Java at runtime - but since
 * the oil biomes themselves are gone, there's nothing left needing dictionary tags. {@code
 * MinecraftForge.TERRAIN_GEN_BUS}/{@code RegistryEvent.Register<Biome>} (biome registration) likewise have no
 * modern equivalent and nothing left to use them for. */
public class BCEnergyWorldGen {
    public static void init() {
        if (BCEnergyConfig.enableOilOceanBiome) {
            BCLog.logger.info("[energy.oilgen] Oil generation will be boosted in ocean biomes.");
        } else {
            BCLog.logger.info("[energy.oilgen] Not boosting oil generation in ocean biomes, as it has been disabled by the config file.");
        }
        if (BCEnergyConfig.enableOilDesertBiome) {
            BCLog.logger.info("[energy.oilgen] Oil generation will be boosted in desert biomes.");
        } else {
            BCLog.logger.info("[energy.oilgen] Not boosting oil generation in desert biomes, as it has been disabled by the config file.");
        }
        if (BCCoreConfig.worldGen) {
            if (BCEnergyConfig.enableOilGeneration) {
                // Porting note: OilGenerator has no @SubscribeEvent methods - NeoForge.EVENT_BUS.register(...)
                // threw "has no @SubscribeEvent methods, but register was called anyway." Nothing actually calls
                // OilGenerator#generateChunk anywhere in the codebase either; the 1.12 chunk-population hook
                // this used to be wired to was dropped during porting (1.12's PopulateChunkEvent has no direct
                // equivalent - modern world-gen structure placement is data-driven via Feature/PlacedFeature
                // JSON, not an event-bus hook). Tracked as a known gap - oil spout generation does not currently
                // run during world generation.
                BCLog.logger.info("[energy.oilgen] Oil spout generator not wired up (tracked porting gap)");
            } else {
                BCLog.logger.info("[energy.oilgen] Not registering the oil spout generator, as it has been disabled by the config file.");
            }
        } else {
            BCLog.logger.info("[energy.oilgen] Not registering any world-gen, as everything has been disabled by the config file.");
        }
    }
}
