package buildcraft.energy;

import java.time.LocalDateTime;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;

import buildcraft.api.core.BCLog;

// TODO: Port to NeoForge 1.21 ModConfigSpec system.
// All values are hardcoded defaults for now.
public class BCEnergyConfig {

    public static boolean enableOilOceanBiome = true;
    public static boolean enableOilDesertBiome = true;

    public static boolean enableOilGeneration = true;
    public static double oilWellGenerationRate = 1.0;
    public static boolean enableOilSpouts = true;
    public static boolean enableOilBurn = true;
    public static boolean oilIsSticky = false;
    public static boolean enableRfEngine = false;
    public static boolean enableMjDynamo = false;

    public static int smallSpoutMinHeight = 6;
    public static int smallSpoutMaxHeight = 12;
    public static int largeSpoutMinHeight = 10;
    public static int largeSpoutMaxHeight = 20;

    public static double smallOilGenProb = 0.02;
    public static double mediumOilGenProb = 0.001;
    public static double largeOilGenProb = 0.0004;

    public static boolean excludedDimensionsIsBlackList = true;
    public static final Set<Identifier> excessiveBiomes = new HashSet<>();
    public static final Set<Identifier> surfaceDepositBiomes = new HashSet<>();
    public static final Set<Identifier> excludedBiomes = new HashSet<>();
    public static boolean excludedBiomesIsBlackList = true;
    public static SpecialEventType christmasEventStatus = SpecialEventType.DAY_ONLY;

    public static void preInit() {
        excessiveBiomes.add(Identifier.parse(BCEnergy.MODID + ":oil_desert"));
        excessiveBiomes.add(Identifier.parse(BCEnergy.MODID + ":oil_ocean"));
        excludedBiomes.add(Identifier.parse("minecraft:nether_wastes"));
        excludedBiomes.add(Identifier.parse("minecraft:the_end"));
    }

    /** <b>Porting note:</b> 1.12 validated against {@code ForgeRegistries.BIOMES} (a static registry). Biomes are
     * a dynamic, datapack-driven registry in modern MC, only available once the server's {@code RegistryAccess}
     * exists - called from {@code BCEnergy}'s {@code ServerStartingEvent} handler (the closest modern equivalent
     * of "after the biome registry event fired"), rather than post-init. */
    public static void validateBiomeNames(RegistryAccess registryAccess) {
        var biomes = registryAccess.lookupOrThrow(Registries.BIOME);

        Set<Identifier> invalids = new HashSet<>();
        addInvalidBiomeNames(excessiveBiomes, biomes, invalids);
        addInvalidBiomeNames(excludedBiomes, biomes, invalids);
        addInvalidBiomeNames(surfaceDepositBiomes, biomes, invalids);

        if (invalids.isEmpty()) {
            return;
        }

        List<Identifier> invalidList = new ArrayList<>(invalids);
        invalidList.sort(Comparator.comparing(Identifier::toString));

        List<Identifier> allValid = new ArrayList<>(biomes.keySet());
        allValid.sort(Comparator.comparing(Identifier::toString));

        BCLog.logger.warn("****************************************************");
        BCLog.logger.warn("*");
        BCLog.logger.warn("* Unknown biome name detected in buildcraft config!");
        for (Identifier invalid : invalidList) {
            BCLog.logger.warn("* - " + invalid);
        }
        BCLog.logger.warn("* Valid biome names are:");
        for (Identifier valid : allValid) {
            BCLog.logger.warn("* - " + valid);
        }
        BCLog.logger.warn("*");
        BCLog.logger.warn("****************************************************");
    }

    private static void addInvalidBiomeNames(Set<Identifier> set, net.minecraft.core.Registry<Biome> biomes, Set<Identifier> invalids) {
        for (Identifier id : set) {
            if (!biomes.containsKey(id)) {
                invalids.add(id);
            }
        }
    }

    public enum SpecialEventType {
        DISABLED,
        DAY_ONLY,
        MONTH,
        ENABLED;

        public final String lowerCaseName = name().toLowerCase(Locale.ROOT);

        public boolean isEnabled(MonthDay date) {
            if (this == DISABLED) {
                return false;
            }
            if (this == ENABLED) {
                return true;
            }
            LocalDateTime now = LocalDateTime.now();
            if (now.getMonth() != date.getMonth()) {
                return false;
            }
            if (this == MONTH) {
                return true;
            }
            int thisDay = now.getDayOfMonth();
            int wantedDay = date.getDayOfMonth();
            return thisDay >= wantedDay - 1 && thisDay <= wantedDay + 1;
        }
    }
}
