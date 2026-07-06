/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import net.neoforged.neoforge.fluids.FluidStack;

/** <b>Porting note:</b> {@code path} looks unassigned ({@code = null}) and is never written to anywhere in this
 * class - it's actually populated by Gson reflection when the owning {@code JsonRule} is deserialized from a
 * rules JSON file (same pattern as {@code RequiredExtractorItem#path} - see its porting note). It must stay a
 * regular mutable field for that to keep working, hence the suppression below. */
public class RequiredExtractorTank extends RequiredExtractor {
    @SuppressWarnings("FieldMayBeFinal")
    private NbtPath path = null;

    /** <b>Porting note:</b> {@code FluidStack.loadFluidStackFromNBT(CompoundTag)} (1.12.2, with an explicit
     * {@code "Empty"} sentinel key meaning "no fluid") doesn't exist anymore. {@link FluidStack#OPTIONAL_CODEC}
     * is the modern replacement (mirrors {@code ItemStack#OPTIONAL_CODEC}, already used elsewhere in this port)
     * - it already encodes "empty" as its own case internally, so the old explicit {@code
     * nbt.contains("Empty")} check is gone too; {@code parse(...).result()} just naturally returns {@code
     * Optional.empty()} for that case. */
    @Nonnull
    @Override
    public List<FluidStack> extractFluidsFromBlock(@Nonnull BlockState blockState, @Nullable CompoundTag tileNbt) {
        return Optional.ofNullable(path.get(tileNbt))
            .map(CompoundTag.class::cast)
            .flatMap(nbt -> FluidStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, nbt).result())
            .map(Collections::singletonList)
            .orElseGet(Collections::emptyList);
    }

    @Nonnull
    @Override
    public List<FluidStack> extractFluidsFromEntity(@Nonnull CompoundTag entityNbt) {
        return Optional.ofNullable(path.get(entityNbt))
            .map(CompoundTag.class::cast)
            .flatMap(nbt -> FluidStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, nbt).result())
            .map(Collections::singletonList)
            .orElseGet(Collections::emptyList);
    }
}
