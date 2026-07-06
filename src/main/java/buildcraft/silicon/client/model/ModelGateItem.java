/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.model;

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
import buildcraft.silicon.gate.GateVariant;
import buildcraft.silicon.item.ItemPluggableGate;

/** <b>Porting note:</b> 1.12's {@code IBakedModel} (implemented directly here) plus its
 * {@code GateOverride extends ItemOverrideList} inner class (re-resolving a different baked model per stack,
 * based on the stack's {@link GateVariant}) don't exist any more - the entire override-list indirection
 * collapses away, since the modern {@link ItemModel#update} already receives the live {@link ItemStack}
 * directly. This is now a real {@link ItemModel}: {@link #update} reads the stack's variant straight off the
 * passed-in {@code item} param and delegates to a cached {@link ModelItemSimple} (already a real, fully-ported
 * {@link ItemModel} implementation) built from that variant's baked quads - the same {@code getQuads}/{@code
 * cached} logic as before, just keyed to build a whole {@code ModelItemSimple} instead of a bare quad list.
 * <p>
 * Added a minimal {@link Unbaked} (a {@code MapCodec}-registered, data-driven model type, the modern
 * replacement for runtime {@code ItemModelMesher} registration - see {@code FacadeItemColours}'s class javadoc
 * for the parallel {@code ItemTintSource} redesign) so this is ready to be wired up via
 * {@code RegisterItemModelsEvent#register(Identifier, MapCodec)} once the gate item's model JSON references it
 * - that wiring, plus the JSON itself, is asset/registration work belonging to the same already-flagged
 * {@code task_33153922} as {@code FacadeItemColours}/{@code GateMeshDefinition}, not repeated here. */
public final class ModelGateItem implements ItemModel {
    public static final ModelGateItem INSTANCE = new ModelGateItem();

    private static final Map<GateVariant, ModelItemSimple> cached = new HashMap<>();

    private ModelGateItem() {
    }

    public static void onModelBake() {
        cached.clear();
    }

    private static ModelItemSimple getModel(GateVariant variant) {
        return cached.computeIfAbsent(variant, ModelGateItem::buildModel);
    }

    private static ModelItemSimple buildModel(GateVariant variant) {
        List<BakedQuad> list = new ArrayList<>();
        MutableQuad[] quads = BCSiliconModels.getGateStaticQuads(Direction.WEST, variant);
        for (MutableQuad q : quads) {
            list.add(q.toBakedItem());
        }
        for (MutableQuad q : BCSiliconModels.GATE_DYNAMIC.getCutoutQuads()) {
            list.add(q.toBakedItem());
        }
        return new ModelItemSimple(list, ModelItemSimple.TRANSFORM_PLUG_AS_ITEM_BIGGER, false);
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        GateVariant variant = ItemPluggableGate.getVariant(StackUtil.asNonNull(item));
        getModel(variant).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is built entirely in Java from the live GateVariant.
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
