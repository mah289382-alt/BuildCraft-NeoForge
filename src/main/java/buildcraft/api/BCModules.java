package buildcraft.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.resources.Identifier;

import net.neoforged.fml.ModList;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code Identifier} → {@code Identifier}</li>
 *   <li>{@code ModelResourceLocation} removed — model locations are now handled via JSON/data-gen; method stubbed</li>
 *   <li>{@code Loader.instance().hasReachedState(LoaderState.PREINITIALIZATION)} removed — always safe to query after mod constructor</li>
 *   <li>{@code Loader.isModLoaded(id)} → {@code ModList.get().isLoaded(id)}</li>
 * </ul>
 */
public enum BCModules implements IBuildCraftMod {
    LIB,
    // Base module for all BC.
    CORE,
    // Potentially optional modules for adding more BC functionality
    BUILDERS,
    ENERGY,
    FACTORY,
    ROBOTICS,
    SILICON,
    TRANSPORT,
    // Optional module for compatibility with other mods
    COMPAT;

    public static final BCModules[] VALUES = values();
    private static boolean hasChecked = false;
    private static BCModules[] loadedModules, missingModules;

    public final String lowerCaseName = name().toLowerCase(Locale.ROOT);
    // Bit hacky, but it works as this is all english
    public final String camelCaseName = name().charAt(0) + lowerCaseName.substring(1);
    private final String modId = "buildcraft" + lowerCaseName;
    private boolean loaded;

    private static void checkLoadStatus() {
        if (hasChecked) {
            return;
        }
        load0();
    }

    private static synchronized void load0() {
        if (hasChecked) {
            return;
        }
        // NeoForge: ModList is available from mod constructor onward — no state check needed
        List<BCModules> found = new ArrayList<>(), missing = new ArrayList<>();
        for (BCModules module : VALUES) {
            module.loaded = ModList.get().isLoaded(module.modId);
            if (module.loaded) {
                found.add(module);
            } else {
                missing.add(module);
            }
        }
        loadedModules = found.toArray(new BCModules[0]);
        missingModules = missing.toArray(new BCModules[0]);
        hasChecked = true;
    }

    @Nullable
    public static BCModules getBcMod(String testModId) {
        for (BCModules mod : VALUES) {
            if (mod.modId.equals(testModId)) {
                return mod;
            }
        }
        return null;
    }

    public static boolean isBcMod(String testModId) {
        return getBcMod(testModId) != null;
    }

    public static BCModules[] getLoadedModules() {
        checkLoadStatus();
        return loadedModules;
    }

    public static BCModules[] getMissingModules() {
        checkLoadStatus();
        return missingModules;
    }

    @Override
    public String getModId() {
        return modId;
    }

    public boolean isLoaded() {
        checkLoadStatus();
        return loaded;
    }

    public Identifier createLocation(String path) {
        return Identifier.fromNamespaceAndPath(getModId(), path);
    }

    /**
     * @deprecated ModelResourceLocation was removed — model locations are now declared in JSON blockstate/item files.
     *             This method returns a string representation only; do not use for actual model loading.
     */
    @Deprecated
    public String createModelLocation(String path, String variant) {
        return getModId() + ":" + path + "#" + variant;
    }

    /** @deprecated See {@link #createModelLocation(String, String)}. */
    @Deprecated
    public String createModelLocation(String pathAndVariant) {
        return getModId() + ":" + pathAndVariant;
    }
}
