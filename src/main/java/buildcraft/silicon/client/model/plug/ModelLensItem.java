/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.model.plug;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import org.joml.Matrix4fc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.misc.StackUtil;

import buildcraft.silicon.BCSiliconModels;
import buildcraft.silicon.item.ItemPluggableLens.LensData;

/** <b>Porting note:</b> mirrors {@code ModelGateItem}/{@code ModelFacadeItem}'s redesign exactly - see
 * {@code ModelGateItem}'s class javadoc for the full explanation of why 1.12's {@code IBakedModel}/{@code
 * LensOverride extends ItemOverrideList} indirection collapses away under the modern
 * {@link ItemModel#update}. The old damage-indexed {@code List<List<BakedQuad>> cached} (size 34, keyed by
 * {@code stack.getDamageValue()} 0-33) no longer makes sense at all - {@code LensData}'s damage-based encoding
 * was itself already removed in {@code ItemPluggableLens}'s own port (replaced with NBT-backed
 * colour/filter fields, see that class's javadoc), so this is now a real {@code Map<LensData, ModelItemSimple>}
 * keyed directly on the decoded colour+filter pair (added {@code equals}/{@code hashCode} to {@code LensData}
 * for this, matching the precedent {@code GateVariant} already set as a {@code ModelGateItem} cache key).
 * Added the same minimal {@link Unbaked} as the sibling files, for the same reason (tracked under
 * {@code task_33153922}, not wired up here). */
public final class ModelLensItem implements ItemModel {
    public static final ModelLensItem INSTANCE = new ModelLensItem();

    private static final Map<LensData, ModelItemSimple> cached = new HashMap<>();

    private ModelLensItem() {
    }

    public static void onModelBake() {
        cached.clear();
    }

    private static ModelItemSimple getModel(LensData data) {
        return cached.computeIfAbsent(data, ModelLensItem::buildModel);
    }

    private static ModelItemSimple buildModel(LensData data) {
        List<BakedQuad> list = new ArrayList<>();
        Direction side = Direction.WEST;
        MutableQuad[] cutout;
        MutableQuad[] translucent;
        if (data.isFilter) {
            cutout = BCSiliconModels.getFilterCutoutQuads(side, data.colour);
            translucent = BCSiliconModels.getFilterTranslucentQuads(side, data.colour);
        } else {
            cutout = BCSiliconModels.getLensCutoutQuads(side, data.colour);
            translucent = BCSiliconModels.getLensTranslucentQuads(side, data.colour);
        }
        for (MutableQuad q : cutout) {
            list.add(q.toBakedItem());
        }
        for (MutableQuad q : translucent) {
            list.add(q.toBakedItem());
        }
        return new ModelItemSimple(list, ModelItemSimple.TRANSFORM_PLUG_AS_ITEM, false);
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        LensData data = new LensData(StackUtil.asNonNull(item));
        getModel(data).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is baked entirely in Java from the live LensData.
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
