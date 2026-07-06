/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.resources.Identifier;

import buildcraft.api.BCModules;

import buildcraft.lib.fluid.BCFluidEntry;
import buildcraft.lib.fluid.FluidManager;

public class BCEnergyFluids {
    public static BCFluidEntry[] crudeOil;
    /** All 3 fuels (no residue) */
    public static BCFluidEntry[] oilDistilled;
    /** The 3 heaviest components (fuelLight, fuelDense and oilResidue) */
    public static BCFluidEntry[] oilHeavy;
    /** The 2 lightest fuels (no dense fuel) */
    public static BCFluidEntry[] fuelMixedLight;
    /** The 2 heaviest fuels (no gaseous fuel) */
    public static BCFluidEntry[] fuelMixedHeavy;
    /** The 2 heaviest products (fuelDense and oilResidue) */
    public static BCFluidEntry[] oilDense;

    // End products in order from least to most dense
    public static BCFluidEntry[] fuelGaseous;
    public static BCFluidEntry[] fuelLight;
    public static BCFluidEntry[] fuelDense;
    public static BCFluidEntry[] oilResidue;

    public static BCFluidEntry tar;

    public static final List<BCFluidEntry> allFluids = new ArrayList<>();

    public static void preInit() {
        int[][] data = { //@formatter:off
            // Tabular form of all the fluid values
            // density, viscosity, boil, spread,  tex_light,   tex_dark, sticky, flammable
            {      900,      2000,    3,      6, 0x50_50_50, 0x05_05_05,      1,         1 },// Crude Oil
            {     1200,      4000,    3,      4, 0x10_0F_10, 0x42_10_42,      1,         0 },// Residue
            {      850,      1800,    3,      6, 0xA0_8F_1F, 0x42_35_20,      1,         1 },// Heavy Oil
            {      950,      1600,    3,      5, 0x87_6E_77, 0x42_24_24,      1,         1 },// Dense Oil
            {      750,      1400,    2,      8, 0xE4_AF_78, 0xB4_7F_00,      0,         1 },// Distilled Oil
            {      600,       800,    2,      7, 0xFF_AF_3F, 0xE0_7F_00,      0,         1 },// Dense Fuel
            {      700,      1000,    2,      7, 0xF2_A7_00, 0xC4_87_00,      0,         1 },// Mixed Heavy Fuels
            {      400,       600,    1,      8, 0xFF_FF_30, 0xE4_CF_00,      0,         1 },// Light Fuel
            {      650,       900,    1,      9, 0xF6_D7_00, 0xC4_B7_00,      0,         1 },// Mixed Light Fuels
            {      300,       500,    0,     10, 0xFA_F6_30, 0xE0_D9_00,      0,         1 },// Gas Fuel
        };//@formatter:on
        if (BCModules.FACTORY.isLoaded()) {
            int index = 0;

            // Add all of the fluid states
            crudeOil = defineFluids(data[index++], "oil");
            oilResidue = defineFluids(data[index++], "oil_residue");
            oilHeavy = defineFluids(data[index++], "oil_heavy");
            oilDense = defineFluids(data[index++], "oil_dense");
            oilDistilled = defineFluids(data[index++], "oil_distilled");
            fuelDense = defineFluids(data[index++], "fuel_dense");
            fuelMixedHeavy = defineFluids(data[index++], "fuel_mixed_heavy");
            fuelLight = defineFluids(data[index++], "fuel_light");
            fuelMixedLight = defineFluids(data[index++], "fuel_mixed_light");
            fuelGaseous = defineFluids(data[index++], "fuel_gaseous");
        } else {
            crudeOil = new BCFluidEntry[] { defineFluid(data[0], 0, "oil") };
            oilResidue = new BCFluidEntry[0];
            oilHeavy = new BCFluidEntry[0];
            oilDense = new BCFluidEntry[0];
            oilDistilled = new BCFluidEntry[0];
            fuelDense = new BCFluidEntry[0];
            fuelMixedHeavy = new BCFluidEntry[0];
            fuelLight = new BCFluidEntry[] { defineFluid(data[7], 0, "fuel_light") };
            fuelMixedLight = new BCFluidEntry[0];
            fuelGaseous = new BCFluidEntry[0];
        }
    }

    private static BCFluidEntry[] defineFluids(int[] data, String name) {
        BCFluidEntry[] arr = new BCFluidEntry[3];
        for (int h = 0; h < 3; h++) {
            arr[h] = defineFluid(data, h, name);
        }
        return arr;
    }

    private static BCFluidEntry defineFluid(int[] data, int heat, String name) {
        final int density = data[0];
        final int baseViscosity = data[1];
        final int boilPoint = data[2];
        final int baseQuanta = data[3];
        final int texLight = data[4];
        final int texDark = data[5];
        final boolean sticky = BCEnergyConfig.oilIsSticky && data[6] == 1;
        final boolean flammable = BCEnergyConfig.enableOilBurn ? data[7] == 1 : false;

        String fullName = name + "_heat_" + heat;
        int tempAdjustedViscosity = baseViscosity * (4 - heat) / 4;
        int boilAdjustedDensity = density * (heat >= boilPoint ? -1 : 1);

        String fluidTexture = "buildcraftenergy:blocks/fluids/" + name + "_heat_" + heat;
        // Distance that the fluid will travel — higher heat values travel a little further. Modern
        // BaseFlowingFluid's analogue of 1.12's quanta-per-block is slopeFindDistance (vanilla water=4, lava=2).
        int slopeFindDistance = baseQuanta + (baseQuanta > 6 ? heat : heat / 2);

        BCFluidEntry def = FluidManager.registerFluid(
            fullName,
            Identifier.parse(fluidTexture + "_still"),
            Identifier.parse(fluidTexture + "_flow"),
            boilAdjustedDensity,
            tempAdjustedViscosity,
            300 + 20 * heat,
            flammable,
            sticky,
            heat,
            true,
            slopeFindDistance,
            getMapColor(texDark)
        );
        def.getFluidType().setColour(texLight, texDark);

        allFluids.add(def);
        return def;
    }

    private static MapColor getMapColor(int color) {
        MapColor bestMapColor = MapColor.COLOR_BLACK;
        int currentDifference = Integer.MAX_VALUE;

        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        for (int id = 0; id <= 63; id++) {
            MapColor mapColor = MapColor.byId(id);
            if (mapColor.col == 0) {
                continue;
            }
            int mr = (mapColor.col >> 16) & 0xFF;
            int mg = (mapColor.col >> 8) & 0xFF;
            int mb = mapColor.col & 0xFF;

            int dr = mr - r;
            int dg = mg - g;
            int db = mb - b;

            int difference = dr * dr + dg * dg + db * db;

            if (difference < currentDifference) {
                currentDifference = difference;
                bestMapColor = mapColor;
            }
        }
        return bestMapColor;
    }
}
