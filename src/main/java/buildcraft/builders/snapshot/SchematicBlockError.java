/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

import buildcraft.api.schematics.ISchematicBlock;
import buildcraft.api.schematics.SchematicBlockContext;

/** A "pass-through" placeholder substituted by {@link SchematicBlockManager#readFromNBTOrError} wherever a real
 * palette entry fails to load - e.g. it came from a block type whose mod has since been removed, or its data is
 * otherwise unreadable. This is the class {@link Blueprint#deserializeNBT}'s own original TODO asked for: it
 * lets the rest of an otherwise-valid blueprint still load successfully instead of one bad palette entry
 * failing the whole structure.
 * <p>
 * Acts as air for building purposes (matching that TODO's own stated fallback), but round-trips the original
 * failing {@code {"name": ..., "data": ...}} tag through {@link #serializeNBT()}/{@link
 * #deserializeNBT(CompoundTag)} unchanged, so saving and reloading an already-broken blueprint doesn't
 * permanently discard the unrecognized data - {@link SchematicBlockManager#readFromNBTOrError} always retries
 * the original tag through the real factory lookup on every load, so if the missing mod is re-added later the
 * entry recovers automatically.
 * <p>
 * Registered with an always-false predicate in {@code BCBuildersSchematics} - this type is never selected while
 * scanning the world (there's no real block in the world that should ever become one of these), only ever
 * constructed directly by {@link SchematicBlockManager#readFromNBTOrError}, or implicitly via {@code
 * SchematicBlockFactory}'s own bookkeeping when re-serializing an existing instance. */
public class SchematicBlockError implements ISchematicBlock {
    public static final String FACTORY_NAME = "error";

    private CompoundTag originalTag = new CompoundTag();
    private String errorMessage = "";

    @Override
    public void init(SchematicBlockContext context) {
        // Never constructed via the normal world-scanning path (see its registered predicate) - intentionally
        // a no-op.
    }

    @Override
    public boolean isAir() {
        return true;
    }

    @Override
    public ISchematicBlock getRotated(Rotation rotation) {
        // No real orientation to rotate - the underlying block type couldn't even be determined.
        return this;
    }

    @Override
    public boolean canBuild(Level world, BlockPos blockPos) {
        return false;
    }

    @Override
    public boolean build(Level world, BlockPos blockPos) {
        return true;
    }

    @Override
    public boolean buildWithoutChecks(Level world, BlockPos blockPos) {
        return true;
    }

    @Override
    public boolean isBuilt(Level world, BlockPos blockPos) {
        return true;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        nbt.put("originalTag", originalTag.copy());
        nbt.putString("errorMessage", errorMessage);
        return nbt;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        originalTag = nbt.getCompoundOrEmpty("originalTag").copy();
        errorMessage = nbt.getStringOr("errorMessage", "");
    }

    /** @return a human-readable description of why the original palette entry failed to load - intended to be
     *         shown in a blueprint's tooltip, per this class's own originating porting-note intent ("show up in
     *         the tooltip as an error"). Tooltip wiring itself is a separate, UI-layer follow-up - this just
     *         exposes the message for it to use. */
    public String getErrorMessage() {
        return errorMessage;
    }

    /** @return the original, unrecognized {@code {"name": ..., "data": ...}} schematic-block tag this
     *         placeholder is standing in for. */
    public CompoundTag getOriginalTag() {
        return originalTag.copy();
    }

    static SchematicBlockError create(CompoundTag originalTag, String errorMessage) {
        SchematicBlockError error = new SchematicBlockError();
        error.originalTag = originalTag.copy();
        error.errorMessage = errorMessage;
        return error;
    }
}
