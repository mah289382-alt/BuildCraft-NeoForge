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
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/** <b>Porting note:</b> {@code path} looks unassigned ({@code = null}) and is never written to anywhere in this
 * class - it's actually populated by Gson reflection when the owning {@link JsonRule} is deserialized from a
 * rules JSON file (mirrors {@code JsonRule#requiredExtractors}, which is the same {@code = null}-then-Gson-fills
 * -it-in pattern). It must stay a regular mutable field for that to keep working, hence the suppression below. */
public class RequiredExtractorItem extends RequiredExtractor {
    @SuppressWarnings("FieldMayBeFinal")
    private NbtPath path = null;

    /** <b>Porting note:</b> {@code new ItemStack(CompoundTag)} (1.12.2, deserializing a full stack - item +
     * count + tag - from NBT) doesn't exist anymore. {@link ItemStack#OPTIONAL_CODEC} is the modern
     * replacement (same one already used for this elsewhere in this port, e.g. {@code ItemHandlerSimple
     * #deserializeNBT}) - {@code parse(...).result()} returns an {@code Optional<ItemStack>} directly, already
     * filtering out anything that fails to parse (which {@code .map(ItemStack::new)} never could). */
    @Nonnull
    @Override
    public List<ItemStack> extractItemsFromBlock(@Nonnull BlockState blockState, @Nullable CompoundTag tileNbt) {
        return Optional.ofNullable(path.get(tileNbt))
            .map(CompoundTag.class::cast)
            .flatMap(tag -> ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result())
            .map(Collections::singletonList)
            .orElseGet(Collections::emptyList);
    }

    @Nonnull
    @Override
    public List<ItemStack> extractItemsFromEntity(@Nonnull CompoundTag entityNbt) {
        return Optional.ofNullable(path.get(entityNbt))
            .map(CompoundTag.class::cast)
            .flatMap(tag -> ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag).result())
            .map(Collections::singletonList)
            .orElseGet(Collections::emptyList);
    }
}
