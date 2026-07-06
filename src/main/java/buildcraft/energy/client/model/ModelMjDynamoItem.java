/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.client.model;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;

import org.joml.Matrix4fc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.MutableQuad;

import buildcraft.energy.BCEnergyModels;

/** <b>Porting note:</b> mirrors {@code ModelEngineItem} (see its class javadoc for the full redesign) - the
 * MJ dynamo is registered as a single, non-variant item (unlike the multi-variant "engine" item), so this just
 * lazily bakes and caches one fixed-pose {@link ModelItemSimple} the first time it's needed. */
public final class ModelMjDynamoItem implements ItemModel {
    public static final ModelMjDynamoItem INSTANCE = new ModelMjDynamoItem();

    @Nullable
    private static ModelItemSimple cached;

    private ModelMjDynamoItem() {
    }

    public static void onModelBake() {
        cached = null;
    }

    private static ModelItemSimple getModel() {
        if (cached == null) {
            List<BakedQuad> list = new ArrayList<>();
            for (MutableQuad q : BCEnergyModels.getMjDynamoItemQuads()) {
                list.add(q.toBakedItem());
            }
            cached = new ModelItemSimple(list, ModelItemSimple.TRANSFORM_BLOCK, true);
        }
        return cached;
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        getModel().update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is built entirely in Java.
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return INSTANCE;
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
