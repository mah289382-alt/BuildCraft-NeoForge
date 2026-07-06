/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/** <b>Porting note:</b> {@code extends net.minecraftforge.fluids.Fluid} (the removed 1.12 data-holder class)
 * -&gt; {@code extends BaseFlowingFluid} (NeoForge's modern generic configurable flowing-fluid base, the direct
 * counterpart of vanilla's hand-written {@code WaterFluid}/{@code LavaFluid}). Like vanilla fluids, this needs to
 * be split into {@link Source} and {@link Flowing} registry entries rather than one object - see {@link
 * buildcraft.lib.fluid.FluidManager#registerFluid} for how the two get wired together. The old "sticky" (web-like
 * slow movement) behaviour - originally on {@code BCFluidBlock#onEntityCollidedWithBlock} - moved here, since
 * fluid/entity interaction is driven by the {@code Fluid} class itself in the modern API (see vanilla's own
 * {@code WaterFluid#entityInside}), not the block. */
public abstract class BCFluid extends BaseFlowingFluid {
    private final boolean sticky;
    private String blockName;
    private BCFluidBlock block;
    private BCFluid counterpart;

    protected BCFluid(BaseFlowingFluid.Properties properties, boolean sticky) {
        super(properties);
        this.sticky = sticky;
    }

    @Override
    public BCFluidType getFluidType() {
        return (BCFluidType) super.getFluidType();
    }

    /** The registry path of this fluid's {@link BCFluidBlock} (e.g. {@code "oil_heat_0"}), set once by
     * {@link FluidManager#registerFluid} at registration time. */
    public String getBlockName() {
        return blockName;
    }

    void setBlockName(String blockName) {
        this.blockName = blockName;
    }

    /** The other half of this fluid's Source/Flowing pair (a {@code Source} fluid's counterpart is its {@code
     * Flowing}, and vice versa), set once by {@link FluidManager#registerFluid}. */
    public BCFluid getCounterpart() {
        return counterpart;
    }

    void setCounterpart(BCFluid counterpart) {
        this.counterpart = counterpart;
    }

    /** The registered {@link BCFluidBlock} for this fluid, set once by {@link FluidManager#registerFluid} at
     * registration time. <b>Porting note:</b> 1.12's {@code Fluid#getBlock()} returned the block directly since
     * fluid and block were the same concept; the modern fluid/block split means this is now a separate stored
     * reference rather than something derivable from the {@code Fluid} object itself. */
    public BCFluidBlock getBlock() {
        return block;
    }

    void setBlock(BCFluidBlock block) {
        this.block = block;
    }

    @Override
    protected void entityInside(Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier) {
        if (sticky) {
            BlockState state = level.getBlockState(pos);
            entity.makeStuckInBlock(state, new Vec3(0.4, 0.4, 0.4));
        }
    }

    /** Porting note: 1.12's density-based displacement ({@code BCFluidBlock}'s constructor populating
     * {@code displacements} for water/lava based on {@code fluid.getDensity()}) has no automatic modern
     * equivalent - {@code BaseFlowingFluid}'s default only allows replacement from directly above, the same as
     * vanilla water. This restores the density-aware behaviour: a denser fluid may displace a less dense one
     * from any direction, not just from above. */
    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction direction) {
        if (other instanceof BCFluid otherBc && otherBc.getFluidType().getDensity() > getFluidType().getDensity()) {
            return !isSame(other);
        }
        return direction == Direction.DOWN && !isSame(other);
    }

    public static class Source extends BCFluid {
        public Source(BaseFlowingFluid.Properties properties, boolean sticky) {
            super(properties, sticky);
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }
    }

    public static class Flowing extends BCFluid {
        public Flowing(BaseFlowingFluid.Properties properties, boolean sticky) {
            super(properties, sticky);
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }
    }
}
