/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render.fluid;

import buildcraft.lib.fluid.BCFluidType;

/** Determines what sprite should be used for rendering fluids.
 *
 * <p><b>Porting note:</b> 1.12's {@code net.minecraftforge.fluids.Fluid} was a single data-holder class with
 * both {@code getStill()}/{@code getFlowing()} texture-location accessors. It was split into the modern {@code
 * Fluid}/{@code FluidType} pair. The still/flow texture locations moved to {@link BCFluidType#getStillTexture()}/
 * {@link BCFluidType#getFlowTexture()} (BuildCraft's own descriptive-properties class - vanilla's {@code
 * FluidType} has no texture-related properties at all in this MC version, see {@code BCFluidType}'s own class
 * javadoc). */
public enum FluidSpriteType {
    /** A completely frozen sprite - it has no animation. Useful if you need to show fluid moving around, and this stops
     * the normal fluid animation being distracting. Note that this sprite is double the size of {@link #STILL} (which
     * it is derived from), but it is just repeating (so that you don't have to calculate multiple quads for a single
     * face whenever the animation crosses over the border of the original sprite) */
    FROZEN,
    /** The sprite that {@link BCFluidType#getStillTexture()} refers to. */
    STILL,
    /** The sprite that {@link BCFluidType#getFlowTexture()} refers to. */
    FLOWING
}
