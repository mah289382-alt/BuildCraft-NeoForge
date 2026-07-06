package buildcraft.energy.event;

import java.time.Month;
import java.time.MonthDay;

import buildcraft.lib.fluid.BCFluidEntry;

import buildcraft.energy.BCEnergyConfig;
import buildcraft.energy.BCEnergyFluids;

/** Used for automatically changing lang entries, fluid colours, and a few other things around christmas time. This is
 * in energy rather than lib because no other module does anything at christmas.
 *
 * <b>Porting note:</b> the lang-entry swap ({@code replaceLangEntries}) used reflection to reach into 1.12's
 * private {@code LanguageMap} singleton and its internal map field, swapping in {@code buildcraft.christmas.*}
 * translation keys at runtime. That internal class no longer exists in this shape (translations load from JSON
 * datapacks through a completely different internal structure) - there's no equivalent private field to hook.
 * Dropped along with the {@code IReloadableResourceManager} reload-listener that re-ran it on resource reload;
 * restoring this flavour feature would need a real (and different) approach, e.g. namespacing the Christmas
 * strings as actual separate translation keys and switching which one {@code LocaleUtil} resolves to, rather
 * than mutating the loaded language map in place. Fluid recolouring (the gameplay-relevant half of this event)
 * is unaffected and still works via {@link BCFluidEntry#getFluidType()}. */
public class ChristmasHandler {

    private static Boolean enabled;

    public static boolean isEnabled() {
        if (enabled == null) {
            throw new IllegalStateException("Unknown until init!");
        }
        return enabled;
    }

    private static void fmlPreInit() {
        enabled = BCEnergyConfig.christmasEventStatus.isEnabled(MonthDay.of(Month.DECEMBER, 25));
        if (isEnabled()) {
            setColours(0xC0_75_34, 0x5A_1D_0c, BCEnergyFluids.crudeOil);
            setColours(0xD4_82_39, 0xD8_7D_33, BCEnergyFluids.oilResidue);
            setColours(0xD4_82_39, 0x5A_1D_0C, BCEnergyFluids.oilHeavy);
            setColours(0xD4_82_39, 0x30_0E_05, BCEnergyFluids.oilDense);
            setColours(0xC0_75_34, 0x8a_3D_1C, BCEnergyFluids.oilDistilled);
            setColours(0x4F_33_2F, 0x30_0E_05, BCEnergyFluids.fuelDense);
            setColours(0x88_44_2D, 0x5A_1d_0C, BCEnergyFluids.fuelMixedHeavy);
            setColours(0x9B_61_39, 0x94_59_31, BCEnergyFluids.fuelLight);
            setColours(0xC0_75_34, 0xB3_68_2C, BCEnergyFluids.fuelMixedLight);
            setColours(0xD6_C9_90, 0xCF_BF_8E, BCEnergyFluids.fuelGaseous);
        }
    }

    public static void fmlPreInitDedicatedServer() {
        fmlPreInit();
    }

    public static void fmlPreInitClient() {
        fmlPreInit();
        // TODO: lang-entry swap dropped — see class javadoc.
    }

    private static void setColours(int lightColour, int darkColour, BCFluidEntry[] fluids) {
        if (fluids != null) {
            for (BCFluidEntry fluid : fluids) {
                buildcraft.lib.fluid.BCFluidType type = fluid.getFluidType();
                type.setColour(lightColour, darkColour);
                if (type.isGaseous()) {
                    type.setGaseous(false);
                }
                if (type.getDensity() < 0) {
                    type.setDensity(-type.getDensity());
                }
            }
        }
    }

}
