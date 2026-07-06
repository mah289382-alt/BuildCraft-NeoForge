/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.client.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import org.joml.Matrix4fc;
import org.joml.Vector3f;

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

import net.minecraft.core.Direction;

import buildcraft.api.BCModules;
import buildcraft.api.enums.EnumEngineType;

import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.item.ItemBlockBCMulti;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.SpriteUtil;

import buildcraft.core.BCCoreModels;
import buildcraft.energy.BCEnergyModels;

/** <b>Porting note:</b> mirrors {@code ModelGateItem}/{@code ModelPipeItem} (see their class javadocs for the
 * full {@code IBakedModel}/{@code ItemOverrideList} -&gt; real {@link ItemModel} redesign). 1.12's equivalent was
 * never a real item model at all - {@code BCCoreModels}/{@code BCEnergyModels#onModelBake(ModelBakeEvent)} baked
 * one fixed-pose {@code ModelItemSimple} per {@link EnumEngineType} directly into Forge's model registry, keyed
 * by {@code EnumEngineType#getItemModelLocation()} (a synthetic key, never a real texture path - confirmed by
 * its target directory never existing in any asset pack). That whole mechanism doesn't exist any more; this
 * does the equivalent by reading the same {@link EnumEngineType} the original encoded as item metadata (now
 * {@link ItemBlockBCMulti#VARIANT_KEY} NBT, same as every other multi-variant item this codebase already ported)
 * and caching one baked model per type. {@code EnumEngineType#STONE}/{@code IRON}/{@code RF} live in the
 * optional {@code energy} module - guarded by {@link BCModules#ENERGY} exactly like {@code ModelFacadeItem}
 * guards its own cross-module {@code BCModules.TRANSPORT} dependency. */
public final class ModelEngineItem implements ItemModel {
    public static final ModelEngineItem INSTANCE = new ModelEngineItem();

    private static final Map<EnumEngineType, ModelItemSimple> cached = new EnumMap<>(EnumEngineType.class);

    private ModelEngineItem() {
    }

    public static void onModelBake() {
        cached.clear();
    }

    private static ModelItemSimple getModel(EnumEngineType type) {
        return cached.computeIfAbsent(type, ModelEngineItem::buildModel);
    }

    private static ModelItemSimple buildModel(EnumEngineType type) {
        MutableQuad[] quads;
        switch (type) {
            case WOOD -> quads = BCCoreModels.getWoodEngineItemQuads();
            case CREATIVE -> quads = BCCoreModels.getCreativeEngineItemQuads();
            case STONE -> quads = BCModules.ENERGY.isLoaded() ? BCEnergyModels.getStoneEngineItemQuads() : MutableQuad.EMPTY_ARRAY;
            case IRON -> quads = BCModules.ENERGY.isLoaded() ? BCEnergyModels.getIronEngineItemQuads() : MutableQuad.EMPTY_ARRAY;
            case RF -> quads = BCModules.ENERGY.isLoaded() ? BCEnergyModels.getRfEngineItemQuads() : MutableQuad.EMPTY_ARRAY;
            default -> quads = MutableQuad.EMPTY_ARRAY;
        }
        List<BakedQuad> list = new ArrayList<>();
        for (MutableQuad q : quads) {
            list.add(q.toBakedItem());
        }
        if (list.isEmpty()) {
            // See ModelFacadeItem's porting note - ModelItemSimple rejects an empty quad list outright (needs
            // at least one quad's sprite for its particle texture). Only reachable if the energy module is
            // missing while a stone/iron/rf-typed engine item somehow still exists.
            MutableQuad fallback = ModelUtil.createFace(
                Direction.NORTH, new Vector3f(0.5f, 0.5f, 0.5f), new Vector3f(0.5f, 0.5f, 0.0f), new UvFaceData()
            );
            fallback.setSprite(SpriteUtil.missingSprite());
            fallback.texFromSprite(SpriteUtil.missingSprite());
            list.add(fallback.toBakedItem());
        }
        return new ModelItemSimple(list, ModelItemSimple.TRANSFORM_BLOCK, true);
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        int variant = NBTUtilBC.getItemData(item).getIntOr(ItemBlockBCMulti.VARIANT_KEY, 0);
        EnumEngineType type = EnumEngineType.fromMeta(variant);
        getModel(type).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is built entirely in Java from the live EnumEngineType.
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
