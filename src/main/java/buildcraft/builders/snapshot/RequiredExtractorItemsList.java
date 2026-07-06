/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import buildcraft.lib.misc.NBTUtilBC;

/** <b>Porting note:</b> {@code path} looks unassigned ({@code = null}) and is never written to anywhere in this
 * class - it's actually populated by Gson reflection when the owning {@code JsonRule} is deserialized from a
 * rules JSON file (same pattern as {@code RequiredExtractorItem#path} - see its porting note). It must stay a
 * regular mutable field for that to keep working, hence the suppression below. */
public class RequiredExtractorItemsList extends RequiredExtractor {
    @SuppressWarnings("FieldMayBeFinal")
    private NbtPath path = null;

    /** <b>Porting note:</b> {@code new ItemStack(CompoundTag)} (1.12.2) doesn't exist anymore - {@link
     * ItemStack#OPTIONAL_CODEC} is the modern replacement (see {@code RequiredExtractorItem}'s porting note for
     * the fuller story). {@code parse(...).result()} already returns an {@code Optional<ItemStack>}, filtering
     * out anything that fails to parse, so {@code flatMap} is used instead of {@code map} to flatten that. */
    @Nonnull
    @Override
    public List<ItemStack> extractItemsFromBlock(@Nonnull BlockState blockState, @Nullable CompoundTag tileNbt) {
        return Optional.ofNullable(path.get(tileNbt))
            .map(NBTUtilBC::readCompoundList)
            .map(stream -> stream
                .flatMap(tag -> ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result().stream())
                .collect(Collectors.toList()))
            .map(Collections::unmodifiableList)
            .orElseGet(Collections::emptyList);
    }

    @Nonnull
    @Override
    public List<ItemStack> extractItemsFromEntity(@Nonnull CompoundTag entityNbt) {
        return Optional.ofNullable(path.get(entityNbt))
            .map(NBTUtilBC::readCompoundList)
            .map(stream -> stream
                .flatMap(tag -> ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result().stream())
                .collect(Collectors.toList()))
            .map(Collections::unmodifiableList)
            .orElseGet(Collections::emptyList);
    }
}
