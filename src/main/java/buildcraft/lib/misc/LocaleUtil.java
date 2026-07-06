/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.world.item.DyeColor;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;
import buildcraft.api.mj.MjAPI;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.BCLibConfig.PowerMode;
import buildcraft.lib.BCLibConfig.TimeGap;
import buildcraft.lib.fluid.Tank;

/** The central class for localizing objects.
 *
 * <p><b>Porting note:</b> 1.12's {@code net.minecraft.util.text.translation.I18n} (a common-side-safe class) is
 * gone. Its obvious modern replacement, {@code net.minecraft.client.resources.language.I18n}, is annotated
 * {@code @OnlyIn(Dist.CLIENT)} - but this class is called from common-side code (e.g. {@code TileQuarry},
 * various {@code Trigger}/{@code Action} classes), so using it here would throw on a dedicated server. Used
 * {@link Language#getInstance()} directly instead - the same underlying data source the client {@code I18n}
 * delegates to, but with no client/server split. On a dedicated server this only has the bundled {@code en_us}
 * translations loaded (no resource packs / selected locale), which matches how the rest of vanilla's
 * common-side code already behaves. {@code Language#getOrDefault(String)} also preserves the original
 * reference-identity "no translation found" check ({@code localized == key}) exactly, since (like 1.12's
 * {@code I18n.translateToLocal}) it returns the very same {@code String} instance passed in when the key isn't
 * found - the client {@code I18n.get(...)} doesn't, since it always reallocates via {@code String.format}. */
@SuppressWarnings("removal") // IFluidTank is @Deprecated(forRemoval = true) but still the live capability interface
public class LocaleUtil {

    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.locale");
    private static final Set<String> failedStrings = new HashSet<>();

    private static final NumberFormat FORMAT_FLUID = NumberFormat.getNumberInstance();
    private static final NumberFormat FORMAT_RF = NumberFormat.getIntegerInstance();

    private static String localeKeyFluidStatic, localeKeyFluidFlow;
    private static String localeKeyFluidStaticCap, localeKeyFluidStaticEmpty, localeKeyFluidStaticFull;
    private static String localeKeyMjStatic, localeKeyMjFlow;
    private static String localeKeyRfStatic, localeKeyRfFlow;

    static {
        BCLibConfig.configChangeListeners.add(LocaleUtil::onConfigChanged);
        onConfigChanged();
    }

    /** Should be called whenever any of the {@link BCLibConfig} options are changed that affect any of the methods in
     * this class. */
    public static void onConfigChanged() {
        boolean bucketStatic = BCLibConfig.useBucketsStatic;
        boolean bucketFlow = BCLibConfig.useBucketsFlow;
        String longName = BCLibConfig.useLongLocalizedName ? "long" : "short";
        String timeGap = BCLibConfig.displayTimeGap == TimeGap.SECONDS ? "seconds." : "";
        localeKeyFluidStatic = "buildcraft.fluid.static." + (bucketStatic ? "bucket." : "milli.") + longName;
        localeKeyFluidFlow = "buildcraft.fluid.flow." + (bucketFlow ? "bucket." : "milli.") + longName;
        localeKeyFluidStaticCap = "buildcraft.fluid.static.cap." + (bucketStatic ? "bucket." : "milli.") + longName;
        localeKeyFluidStaticEmpty = "buildcraft.fluid.empty." + (bucketFlow ? "bucket." : "milli.") + longName;
        localeKeyFluidStaticFull = "buildcraft.fluid.full." + (bucketFlow ? "bucket." : "milli.") + longName;
        localeKeyMjStatic = "buildcraft.mj.static." + longName;
        localeKeyMjFlow = "buildcraft.mj.flow." + timeGap + longName;
        localeKeyRfStatic = "buildcraft.rf.static." + longName;
        localeKeyRfFlow = "buildcraft.rf.flow." + timeGap + longName;
    }

    /** Localizes the give key to the current locale.
     * 
     * @param key The key to localize
     * @return The localized key, or the input key if no localization was found. */
    @SuppressWarnings("StringEquality") // intentional reference-identity check, see class javadoc
    public static String localize(String key) {
        String localized = Language.getInstance().getOrDefault(key);
        if (localized == key) {
            if (DEBUG && failedStrings.add(localized)) {
                BCLog.logger.warn("[lib.locale] Attempted to localize '" + key + "' but no localization existed!");
            }
            return key;
        }
        return localized;
    }

    /** Localizes the given key, and performs {@link String#format(String, Object...)} with the localized value and the
     * arguments given.
     * 
     * @param key The key to localize
     * @param args The arguments to put into the localized key
     * @return The localized string. */
    @SuppressWarnings("StringEquality") // intentional reference-identity check, see class javadoc
    public static String localize(String key, Object... args) {
        String localized = Language.getInstance().getOrDefault(key);
        if (localized == key) {
            if (DEBUG && failedStrings.add(localized)) {
                BCLog.logger.warn("[lib.locale] Attempted to localize '" + key + "' but no localization existed!");
            }
            return key + " " + Arrays.toString(args);
        }
        try {
            return StringUtilBC.formatSafe(localized, args);
        } catch (IllegalFormatException ife) {
            return "Bad Format: " + ife.getMessage();
        }
    }

    /** Checks to see if the given key can be localized.
     * 
     * @param key The key to check
     * @return True if the key could be localized, false if not. */
    public static boolean canLocalize(String key) {
        return Language.getInstance().has(key);
    }

    /** @param colour The {@link DyeColor} to localize.
     * @return a localised name for the given colour. */
    public static String localizeColour(DyeColor colour) {
        // Porting note: DyeColor#getUnlocalizedName is gone - getSerializedName() (e.g. "light_blue") is the
        // modern, predictable per-colour identifier and matches the convention the migrated lang files use.
        return localize("item.fireworksCharge." + colour.getSerializedName());
    }

    /** @param face The {@link Direction} to localize.
     * @return a localised name for the given face. */
    public static String localizeFacing(@Nullable Direction face) {
        return localize("direction." + (face == null ? "center" : face.getName()));
    }

    /** <b>Porting note:</b> previously took the deprecated-for-removal {@code IFluidTank}; {@link Tank} no
     * longer implements it (it's a {@code ResourceHandler<FluidResource>} now), so this takes it directly. */
    public static String localizeFluidStaticAmount(Tank tank) {
        return localizeFluidStaticAmount(tank.getFluidAmount(), tank.getCapacity());
    }

    public static String localizeFluidStaticAmount(int fluidAmount) {
        return localizeFluidStaticAmount(fluidAmount, -1);
    }

    /** Localizes the given fluid amount, out of a given capacity */
    public static String localizeFluidStaticAmount(int fluidAmount, int capacity) {
        if (fluidAmount <= 0) {
            if (capacity > 0) {
                String cap;
                if (BCLibConfig.useBucketsStatic) {
                    cap = FORMAT_FLUID.format(capacity / 1000.0);
                } else {
                    cap = FORMAT_FLUID.format(capacity);
                }
                return localize(localeKeyFluidStaticEmpty, cap);
            }
            return localize("buildcraft.fluid.empty");
        } else {
            String amount;
            String cap;
            if (BCLibConfig.useBucketsStatic) {
                amount = FORMAT_FLUID.format(fluidAmount / 1000.0);
                cap = FORMAT_FLUID.format(capacity / 1000.0);
            } else {
                amount = FORMAT_FLUID.format(fluidAmount);
                cap = FORMAT_FLUID.format(capacity);
            }
            if (capacity == fluidAmount) {
                return localize(localeKeyFluidStaticFull, amount);
            }
            return localize(capacity > 0 ? localeKeyFluidStaticCap : localeKeyFluidStatic, amount, cap);
        }
    }

    public static String localizeFluidFlow(int milliBucketsPerTick) {
        String amount;
        if (BCLibConfig.useBucketsFlow) {
            amount = FORMAT_FLUID.format(milliBucketsPerTick / 50.0);
        } else {
            amount = FORMAT_FLUID.format(milliBucketsPerTick);
        }
        return localize(localeKeyFluidFlow, amount);
    }

    public static String localizeMj(long mj) {
        if (BCLibConfig.powerMode == PowerMode.DISPLAY_RF) {
            return localizeRf((int) (mj / MjAPI.getRfConversion().mjPerRf));
        }
        return localize(localeKeyMjStatic, MjAPI.formatMj(mj));
    }

    public static String localizeMjFlow(long mj) {
        if (BCLibConfig.powerMode == PowerMode.DISPLAY_RF) {
            return localizeRfFlow((int) (mj / MjAPI.getRfConversion().mjPerRf));
        }
        mj = BCLibConfig.displayTimeGap.convertTicksToGap(mj);
        return localize(localeKeyMjFlow, MjAPI.formatMj(mj));
    }

    public static String localizeRf(int rf) {
        return localize(localeKeyRfStatic, formatRf(rf));
    }

    public static String localizeRfFlow(int rf) {
        rf = BCLibConfig.displayTimeGap.convertTicksToGap(rf);
        return localize(localeKeyRfFlow, formatRf(rf));
    }

    public static String formatRf(int rf) {
        return FORMAT_RF.format(rf);
    }

    public static String localizeHeat(double heat) {
        // if (BCLibConfig.useLongLocalizedName) {
        // return localize("buildcraft.heat.long", heat);
        // } else {
        return StringUtilBC.formatSafe("%.2f \u00B0C", heat);
        // }
    }
}
