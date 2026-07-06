/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.model;

import java.util.List;

import javax.annotation.Nullable;

import org.joml.Vector3f;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Provides a simple way of rendering an item model with just a list of quads. This provides some transforms to use
 * that make it simple to render as a block, item or tool (todo)
 *
 * <p><b>Porting note:</b> 1.12's {@code IBakedModel} (a "give me quads for this face/state" interface,
 * implemented directly by this class) doesn't exist anymore - item rendering moved to {@link ItemModel}, whose
 * {@link #update} writes into an {@link ItemStackRenderState} (the same "extract render state, then submit"
 * pattern already used for block-entity rendering elsewhere in this port) rather than just returning a quad
 * list. {@code ItemCameraTransforms}/{@code ItemTransformVec3f} (8 fixed per-context fields, {@code
 * rotation}/{@code translation}/{@code scale} as {@code javax.vecmath} {@code Vector3f}s) -&gt; {@code
 * ItemTransforms}/{@code ItemTransform} (9 fields - one new one, {@code fixedFromBottom}, for the {@code
 * ON_SHELF} display context added since 1.12, given {@link ItemTransform#NO_TRANSFORM} here since BC never had an
 * equivalent - and JOML {@code Vector3f} instead of {@code org.lwjgl.util.vector.Vector3f}). The old {@code
 * isGui3d} flag (whether to light the item like a 3D block instead of a flat GUI icon) maps to {@code
 * ModelRenderProperties.usesBlockLight}, applied per the original 1.12 semantics: GUI items use 3D
 * lighting if the item was constructed as "render like a block" ({@link #TRANSFORM_BLOCK} et al.), exactly as
 * before. */
public class ModelItemSimple implements ItemModel {
    public static final ItemTransforms TRANSFORM_DEFAULT = ItemTransforms.NO_TRANSFORMS;
    public static final ItemTransforms TRANSFORM_BLOCK;
    public static final ItemTransforms TRANSFORM_PLUG_AS_ITEM;
    public static final ItemTransforms TRANSFORM_PLUG_AS_ITEM_BIGGER;
    public static final ItemTransforms TRANSFORM_PLUG_AS_BLOCK;
    public static final ItemTransforms TRANSFORM_ITEM;
    // TODO: TRANSFORM_TOOL

    static {
        // Values taken from "minecraft:models/block/block.json"
        ItemTransform thirdp_left = def(75, 45, 0, 0, 2.5, 0, 0.375);
        ItemTransform thirdp_right = def(75, 225, 0, 0, 2.5, 0, 0.375);
        ItemTransform firstp_left = def(0, 225, 0, 0, 0, 0, 0.4);
        ItemTransform firstp_right = def(0, 45, 0, 0, 0, 0, 0.4);
        ItemTransform head = def(0, 0, 0, 0, 0, 0, 1);
        ItemTransform gui = def(30, 225, 0, 0, 0, 0, 0.625);
        ItemTransform ground = def(0, 0, 0, 0, 3, 0, 0.25);
        ItemTransform fixed = def(0, 0, 0, 0, 0, 0, 0.5);
        TRANSFORM_BLOCK = new ItemTransforms(thirdp_left, thirdp_right, firstp_left, firstp_right, head, gui, ground,
            fixed, ItemTransform.NO_TRANSFORM, ImmutableMap.of());

        ItemTransform item_head = def(0, 0, 0, 0, 0, 0, 1);
        ItemTransform item_gui = def(0, 90, 0, 0, 0, 0, 1);
        ItemTransform item_ground = def(0, 0, 0, 0, 3, 0, 0.5);
        ItemTransform item_fixed = def(0, 0, 0, 0, 0, 0, 0.85);
        firstp_left = def(0, 225, 0, 0, 0, -4, 0.4);
        firstp_right = def(0, 45, 0, 0, 0, -4, 0.4);
        TRANSFORM_PLUG_AS_ITEM = new ItemTransforms(thirdp_left, thirdp_right, firstp_left, firstp_right, item_head,
            item_gui, item_ground, item_fixed, ItemTransform.NO_TRANSFORM, ImmutableMap.of());
        TRANSFORM_PLUG_AS_ITEM_BIGGER = scale(TRANSFORM_PLUG_AS_ITEM, 1.8);

        thirdp_left = def(75, 45, 0, 0, 2.5, 0, 0.375);
        thirdp_right = def(75, 225, 0, 0, 2.5, 0, 0.375);
        firstp_left = def(0, 45, 0, 0, 0, 0, 0.4);
        firstp_right = def(0, 225, 0, 0, 0, 0, 0.4);
        gui = def(30, 135, 0, -3, 1.5, 0, 0.625);
        TRANSFORM_PLUG_AS_BLOCK = new ItemTransforms(thirdp_left, thirdp_right, firstp_left, firstp_right, head, gui,
            ground, fixed, ItemTransform.NO_TRANSFORM, ImmutableMap.of());

        ground = def(0, 0, 0, 0, 2, 0, 0.5);
        head = def(0, 180, 0, 0, 13, 7, 1);
        thirdp_right = def(0, 0, 0, 0, 3, 1, 0.55);
        firstp_right = def(0, -90, 25, 1.13, 3.2, 1.13, 0.68);
        thirdp_left = thirdp_right;
        firstp_left = firstp_right;
        fixed = def(0, 180, 0, 0, 0, 0, 1);
        gui = def(0, 0, 0, 0, 0, 0, 1);
        TRANSFORM_ITEM = new ItemTransforms(thirdp_left, thirdp_right, firstp_left, firstp_right, head, gui, ground,
            fixed, ItemTransform.NO_TRANSFORM, ImmutableMap.of());
    }

    private static ItemTransforms scale(ItemTransforms from, double by) {
        return new ItemTransforms(
            scale(from.thirdPersonLeftHand(), by),
            scale(from.thirdPersonRightHand(), by),
            scale(from.firstPersonLeftHand(), by),
            scale(from.firstPersonRightHand(), by),
            scale(from.head(), by),
            scale(from.gui(), by),
            scale(from.ground(), by),
            scale(from.fixed(), by),
            from.fixedFromBottom(),
            from.moddedTransforms()
        );
    }

    private static ItemTransform scale(ItemTransform from, double by) {
        float s = (float) by;
        Vector3f newScale = new Vector3f(from.scale()).mul(s);
        return new ItemTransform(from.rotation(), from.translation(), newScale);
    }

    private static ItemTransform def(double rx, double ry, double rz, double tx, double ty, double tz,
        double scale) {
        return def((float) rx, (float) ry, (float) rz, (float) tx, (float) ty, (float) tz, (float) scale);
    }

    private static ItemTransform def(float rx, float ry, float rz, float tx, float ty, float tz, float scale) {
        Vector3f rot = new Vector3f(rx, ry, rz);
        Vector3f translate = new Vector3f(tx / 16f, ty / 16f, tz / 16f);
        return new ItemTransform(rot, translate, new Vector3f(scale, scale, scale));
    }

    private final List<BakedQuad> quads;
    private final ItemTransforms transforms;
    private final ModelRenderProperties properties;

    public ModelItemSimple(List<BakedQuad> quads, ItemTransforms transforms, boolean isGui3d) {
        this.quads = quads == null ? ImmutableList.of() : quads;
        if (this.quads.isEmpty()) {
            // Porting note: this means the backing model JSON (a ModelHolderVariable, e.g.
            // "buildcraftfactory:bcmodels/tiles/heat_exchange_static.json") doesn't exist on disk - confirmed
            // assets/buildcraft/models/ doesn't exist at all in this project yet (a separate, not-yet-done
            // asset-authoring task). Callers must check ModelHolderVariable#hasBakedQuads() themselves and skip
            // constructing a model entirely in that case (see BCFactoryModels#onModelBake) rather than relying
            // on a fallback here - missingSprite() isn't safely callable from ModelEvent.ModifyBakingResult time
            // either (throws "Atlas not initialized", confirmed by trying exactly that).
            throw new IllegalArgumentException("Can't build a ModelItemSimple with no quads - no particle texture to derive!");
        }
        Material.Baked particle = new Material.Baked(this.quads.getFirst().materialInfo().sprite(), false);
        this.properties = new ModelRenderProperties(isGui3d, particle, transforms);
        this.transforms = transforms;
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        output.appendModelIdentityElement(this);
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        properties.applyToLayer(layer, displayContext);
        layer.prepareQuadList().addAll(quads);
    }

    public ItemTransforms getItemTransforms() {
        return transforms;
    }
}
