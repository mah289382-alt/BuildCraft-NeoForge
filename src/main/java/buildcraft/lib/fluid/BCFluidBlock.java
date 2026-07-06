/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/** <b>Porting note:</b> {@code extends net.minecraftforge.fluids.BlockFluidClassic} (the removed 1.12 generic
 * flowing-fluid block helper) -&gt; {@code extends net.minecraft.world.level.block.LiquidBlock} (vanilla's modern
 * direct equivalent - a thin {@code Block} shell around a {@code FlowingFluid}; almost all the mechanics
 * {@code BlockFluidClassic} used to implement by hand - spreading, quanta/level handling, displacement - are now
 * built into {@code FlowingFluid}/{@code LiquidBlock} themselves). {@code isEntityInsideMaterial}/
 * {@code onEntityCollidedWithBlock} (water-like-swimming / sticky-web behaviour) moved to {@link BCFluid}, since
 * fluid/entity interaction is driven by the {@code Fluid} class now, not the block - see
 * {@code BCFluid#entityInside}. {@code getFlammability}/{@code getFireSpreadSpeed} are still real overridable
 * hooks (via NeoForge's {@code IBlockExtension}), just with an added leading {@code BlockState} parameter. */
public class BCFluidBlock extends LiquidBlock {
    private final boolean flammable;

    public BCFluidBlock(FlowingFluid fluid, BlockBehaviour.Properties properties, boolean flammable) {
        super(fluid, properties);
        this.flammable = flammable;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter world, BlockPos pos, Direction face) {
        return flammable ? 200 : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter world, BlockPos pos, Direction face) {
        return flammable ? 200 : 0;
    }
}
