/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.fluid;

import net.minecraft.resources.Identifier;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import buildcraft.lib.misc.LocaleUtil;

/** <b>Porting note:</b> 1.12's {@code net.minecraftforge.fluids.Fluid} was a single data-holder class covering
 * both "block mechanics participant" and "visual/descriptive properties" duties. Modern Minecraft (since the
 * Fluid/FluidType split) separates these: {@link BCFluid} (extending {@code BaseFlowingFluid}) now only handles
 * block/flow mechanics, while this class carries the descriptive properties the old {@code BCFluid} used to own
 * directly (density, viscosity, temperature, plus BuildCraft's own heat/heatable extension) - everything that
 * isn't actual flow simulation. Texture (the still/flow {@code Identifier}s) is carried here too, consumed by
 * {@code BCEnergyModels}'s {@code RegisterFluidModelsEvent} subscriber via {@code Material(Identifier)} - actual
 * baking/tinting (the old {@code colour}/{@code light}/{@code dark} fields) moved out of Java into a
 * {@code BlockTintSource}, not needed here since BuildCraft's fluid textures are pre-coloured per variant rather
 * than tinted at render time. {@code MapColor} (used for the map UI) is set directly on the {@code
 * BCFluidBlock}'s {@code BlockBehaviour.Properties} at registration time, since map colour is a block property,
 * not a fluid one, in the modern API. */
public class BCFluidType extends FluidType {
    private final int heat;
    private final boolean heatable;
    private Identifier stillTexture;
    private Identifier flowTexture;

    /** <b>Porting note:</b> these three shadow (and start equal to) the immutable values baked into the base
     * {@code FluidType} via its {@code Properties} at construction time - kept as separate mutable fields (with
     * {@code getDensity()}/{@code getViscosity()} etc. overridden below to read them) purely so {@code
     * ChristmasHandler} can still tweak a fluid's density/gaseous-ness at runtime, matching the 1.12 behaviour of
     * directly mutating fields on a single live {@code Fluid} object. */
    private int density;
    private int viscosity;
    private boolean gaseous;
    private int colourLight;
    private int colourDark;

    public BCFluidType(Properties properties, int heat, boolean heatable) {
        super(properties);
        this.heat = heat;
        this.heatable = heatable;
        this.density = super.getDensity();
        this.viscosity = super.getViscosity();
        this.gaseous = this.density < 0;
    }

    public int getHeatValue() {
        return heat;
    }

    public Identifier getStillTexture() {
        return stillTexture;
    }

    public Identifier getFlowTexture() {
        return flowTexture;
    }

    void setTextures(Identifier stillTexture, Identifier flowTexture) {
        this.stillTexture = stillTexture;
        this.flowTexture = flowTexture;
    }

    public boolean isHeatable() {
        return heatable;
    }

    @Override
    public int getDensity() {
        return density;
    }

    public void setDensity(int density) {
        this.density = density;
    }

    @Override
    public int getViscosity() {
        return viscosity;
    }

    public void setViscosity(int viscosity) {
        this.viscosity = viscosity;
    }

    public boolean isGaseous() {
        return gaseous;
    }

    public void setGaseous(boolean gaseous) {
        this.gaseous = gaseous;
    }

    /** <b>Porting note:</b> 1.12's fluid texture tint lived directly on the {@code Fluid} object and was read by
     * the renderer every frame, so mutating it here was enough to recolour the fluid live. In modern MC, texture
     * tint is supplied by a {@code BlockTintSource}/{@code IClientFluidTypeExtensions} wired up at model-bake
     * time (see {@code RegisterFluidModelsEvent}, used by {@code BCEnergyModels} - itself still a separately
     * unported cluster). These fields are kept so the data survives runtime mutation; nothing reads them for
     * rendering yet until that cluster is finished. */
    public int getColourLight() {
        return colourLight;
    }

    public int getColourDark() {
        return colourDark;
    }

    public void setColour(int light, int dark) {
        this.colourLight = light;
        this.colourDark = dark;
    }

    /** Equivalent of 1.12's {@code Fluid#getLocalizedName(FluidStack)} - the un-heat-suffixed display name. */
    public String getBareLocalizedName(FluidStack stack) {
        return stack.getHoverName().getString();
    }

    /** Equivalent of 1.12's {@code BCFluid#getLocalizedName(FluidStack)} (this class's old override) - appends the
     * heat-tier suffix used by {@code ItemFragileFluidContainer}'s display name. */
    public String getLocalizedName(FluidStack stack) {
        String name = getBareLocalizedName(stack);
        if (heat <= 0 && !heatable) {
            return name;
        }
        return LocaleUtil.localize("buildcraft.fluid.heat_" + heat, name);
    }
}
