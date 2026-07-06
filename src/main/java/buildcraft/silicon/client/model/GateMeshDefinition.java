/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.model;

import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;

import buildcraft.api.BCModules;

import buildcraft.lib.misc.StackUtil;

import buildcraft.silicon.gate.GateVariant;
import buildcraft.silicon.item.ItemPluggableGate;

/** <b>Porting note:</b> {@code ItemMeshDefinition}/{@code ModelResourceLocation} (Forge's old "pick a different
 * baked model for this single Item, per-stack, based on arbitrary stack data" hook, registered at runtime via
 * {@code ItemModelMesher#register(Item, ItemMeshDefinition)}) don't exist anywhere in this MC version - this was
 * the gate item's only caller of that hook, and it was already dropped at the call site
 * ({@code BCSiliconModels}, see its class javadoc) as part of the larger, already-flagged item-icon-baking
 * redesign ({@code task_33153922}): the modern equivalent is a data-driven {@code minecraft:select} item model
 * (JSON) or a custom {@code ItemModel} implementation, neither of which exist yet for this item. Rather than
 * leave this file's real, still-useful logic (resolving a {@link GateVariant}-encoded stack to its
 * variant-specific model identifier) as dead unported code, it's kept as a plain static helper returning a
 * plain {@link Identifier} - the same {@code "gate_complex#<variant>"} lookup key the old
 * {@code ModelResourceLocation} would have produced - ready for whichever real {@code ItemModel}/
 * {@code minecraft:select} wiring eventually consumes it. */
public final class GateMeshDefinition {
    public static final Identifier LOCATION_BASE = BCModules.SILICON.createLocation("gate_complex");

    private GateMeshDefinition() {
    }

    public static Identifier getModelLocation(ItemStack stack) {
        GateVariant variant = ItemPluggableGate.getVariant(StackUtil.asNonNull(stack));
        return Identifier.fromNamespaceAndPath(LOCATION_BASE.getNamespace(), LOCATION_BASE.getPath() + "#" + variant.getVariantName());
    }
}
