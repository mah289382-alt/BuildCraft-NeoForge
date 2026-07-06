/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4fc;
import org.joml.Vector3f;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import buildcraft.api.transport.pipe.EnumPipeColourType;
import buildcraft.api.transport.pipe.IItemPipe;
import buildcraft.api.transport.pipe.PipeDefinition;
import buildcraft.api.transport.pipe.PipeFaceTex;

import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.SpriteUtil;

import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.item.ItemPipeHolder;

/** <b>Porting note:</b> mirrors {@code ModelGateItem}/{@code ModelLensItem} (see their class javadocs for the
 * full explanation of the {@code IBakedModel}/{@code ItemOverrideList} → real {@link ItemModel} redesign - the
 * override-list indirection collapses away entirely, since {@link ItemModel#update} already receives the live
 * {@link ItemStack} directly). {@code PipeItemOverride extends ItemOverrideList}'s {@code handleItemState} body
 * moved into {@link #update}, delegating to a cached {@link ModelItemSimple} per {@code (PipeDefinition, colour)}
 * pair instead of constructing a fresh {@code ModelItemSimple}-as-{@code IBakedModel} on every call.
 * <p>
 * {@code javax.vecmath.Point3f}/{@code Tuple3f}/{@code Vector3f} don't exist any more - confirmed (via the real
 * {@code ModelUtil#createFace} signature) the modern replacement is plain {@code org.joml.Vector3f} for both the
 * "center" and "radius" arguments (joml's {@code Vector3f} implements the {@code Vector3fc} the method expects).
 * <p>
 * Colour is no longer 1.12 metadata ({@code stack.getMetadata()}, 0 = none, 1-16 = {@code DyeColor.byMetadata
 * (colour - 1)}) - {@code ItemPipeHolder} stores it as plain stack NBT now (see its own class javadoc, ported
 * earlier this session), read here via {@code ItemPipeHolder#getColour(ItemStack)} (nullable {@link DyeColor}).
 * {@link #getQuads} is adjusted to take that nullable {@code DyeColor} directly instead of the old int encoding.
 * <p>
 * Added a minimal {@link Unbaked} (a {@code MapCodec}-registered, data-driven model type, the modern replacement
 * for runtime {@code ItemModelMesher} registration), ready to be wired up via {@code
 * RegisterItemModelsEvent#register(Identifier, MapCodec)} once the pipe item's model JSON references it - that
 * wiring, plus the JSON itself, is asset/registration work belonging to the same already-flagged item-icon gap
 * as {@code ModelGateItem}/{@code ModelLensItem}/{@code ModelFacadeItem} (see {@code BCTransportModels}'s class
 * javadoc), not repeated here. */
public final class ModelPipeItem implements ItemModel {
    public static final ModelPipeItem INSTANCE = new ModelPipeItem();

    private static final int INDEX_TOP = 0;
    private static final int INDEX_CENTER = 1;
    private static final int INDEX_BOTTOM = 2;

    private static final MutableQuad[] QUADS_SAME;
    private static final MutableQuad[][] QUADS_DIFFERENT;
    private static final MutableQuad[] QUADS_COLOUR;

    private record CacheKey(PipeDefinition definition, @Nullable DyeColor colour) {
    }

    private static final Map<CacheKey, ModelItemSimple> cached = new HashMap<>();

    static {
        // Same sprite for all 3 sections
        {
            QUADS_SAME = new MutableQuad[6];
            Vector3f center = new Vector3f(0.5f, 0.5f, 0.5f);
            Vector3f radius = new Vector3f(0.25f, 0.5f, 0.25f);
            UvFaceData uvsY = UvFaceData.from16(4, 4, 12, 12);
            UvFaceData uvsXZ = UvFaceData.from16(4, 0, 12, 16);
            for (Direction face : Direction.values()) {
                UvFaceData uvs = face.getAxis() == Axis.Y ? uvsY : uvsXZ;
                QUADS_SAME[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
            }
        }

        // Different sprite for any of the 3 sections
        {
            QUADS_DIFFERENT = new MutableQuad[3][];

            {
                MutableQuad[] cube = new MutableQuad[6];

                Vector3f center = new Vector3f(0.5f, 0.875f, 0.5f);
                Vector3f radius = new Vector3f(0.25f, 0.125f, 0.25f);
                UvFaceData uvsY = UvFaceData.from16(4, 4, 12, 12);
                UvFaceData uvsXZ = UvFaceData.from16(4, 0, 12, 4);
                for (Direction face : Direction.values()) {
                    if (face == Direction.DOWN) {
                        continue;
                    }
                    UvFaceData uvs = face.getAxis() == Axis.Y ? uvsY : uvsXZ;
                    cube[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
                }

                QUADS_DIFFERENT[INDEX_TOP] = cube;
            }

            {
                MutableQuad[] cube = new MutableQuad[6];

                Vector3f center = new Vector3f(0.5f, 0.5f, 0.5f);
                Vector3f radius = new Vector3f(0.25f, 0.25f, 0.25f);
                UvFaceData uvsY = UvFaceData.from16(4, 4, 12, 12);
                UvFaceData uvsXZ = UvFaceData.from16(4, 4, 12, 12);
                for (Direction face : Direction.values()) {
                    if (face.getAxis() == Axis.Y) {
                        continue;
                    }
                    UvFaceData uvs = face.getAxis() == Axis.Y ? uvsY : uvsXZ;
                    cube[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
                }

                QUADS_DIFFERENT[INDEX_CENTER] = cube;
            }

            {
                MutableQuad[] cube = new MutableQuad[6];

                Vector3f center = new Vector3f(0.5f, 0.125f, 0.5f);
                Vector3f radius = new Vector3f(0.25f, 0.125f, 0.25f);
                UvFaceData uvsY = UvFaceData.from16(4, 4, 12, 12);
                UvFaceData uvsXZ = UvFaceData.from16(4, 12, 12, 16);
                for (Direction face : Direction.values()) {
                    if (face == Direction.UP) {
                        continue;
                    }
                    UvFaceData uvs = face.getAxis() == Axis.Y ? uvsY : uvsXZ;
                    cube[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
                }

                QUADS_DIFFERENT[INDEX_BOTTOM] = cube;
            }
        }

        // Translucent Coloured pipes
        {
            QUADS_COLOUR = new MutableQuad[6];
            Vector3f center = new Vector3f(0.5f, 0.5f, 0.5f);
            Vector3f radius = new Vector3f(0.24f, 0.49f, 0.24f);
            UvFaceData uvsY = UvFaceData.from16(4, 4, 12, 12);
            UvFaceData uvsXZ = UvFaceData.from16(4, 0, 12, 16);
            for (Direction face : Direction.values()) {
                UvFaceData uvs = face.getAxis() == Axis.Y ? uvsY : uvsXZ;
                QUADS_COLOUR[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
            }
        }
    }

    private ModelPipeItem() {
    }

    public static void onModelBake() {
        cached.clear();
    }

    private static ModelItemSimple getModel(PipeDefinition def, @Nullable DyeColor colour) {
        return cached.computeIfAbsent(new CacheKey(def, colour), key -> buildModel(key.definition(), key.colour()));
    }

    private static ModelItemSimple buildModel(PipeDefinition def, @Nullable DyeColor colour) {
        PipeFaceTex top = def.itemModelTop;
        PipeFaceTex center = def.itemModelCenter;
        PipeFaceTex bottom = def.itemModelBottom;
        EnumPipeColourType type = def.getColourType();
        TextureAtlasSprite[] sprites = PipeModelCacheBase.generator.getItemSprites(def);
        List<BakedQuad> quads = getQuads(center, top, bottom, sprites, colour, type);
        return new ModelItemSimple(quads, ModelItemSimple.TRANSFORM_BLOCK, true);
    }

    private static List<BakedQuad> getQuads(PipeFaceTex center, PipeFaceTex top, PipeFaceTex bottom,
        TextureAtlasSprite[] sprites, @Nullable DyeColor colour, EnumPipeColourType colourType) {

        List<BakedQuad> quads = new ArrayList<>();

        if (center == top && center == bottom) {
            addQuads(QUADS_SAME, sprites, quads, center);
        } else {
            addQuads(QUADS_DIFFERENT[INDEX_BOTTOM], sprites, quads, bottom);
            addQuads(QUADS_DIFFERENT[INDEX_CENTER], sprites, quads, center);
            addQuads(QUADS_DIFFERENT[INDEX_TOP], sprites, quads, top);
        }

        if (colour != null) {
            int rgb = 0xFF_00_00_00 | ColourUtil.swapArgbToAbgr(ColourUtil.getLightHex(colour));
            if (colourType == EnumPipeColourType.TRANSLUCENT) {
                TextureAtlasSprite sprite = BCTransportSprites.PIPE_COLOUR.getSprite();
                addQuadsColoured(QUADS_COLOUR, quads, sprite, rgb);
            } else if (colourType == EnumPipeColourType.BORDER_OUTER) {
                TextureAtlasSprite sprite = BCTransportSprites.PIPE_COLOUR_BORDER_OUTER.getSprite();
                addQuadsColoured(QUADS_SAME, quads, sprite, rgb);
            } else if (colourType == EnumPipeColourType.BORDER_INNER) {
                TextureAtlasSprite sprite = BCTransportSprites.PIPE_COLOUR_BORDER_INNER.getSprite();
                addQuadsColoured(QUADS_SAME, quads, sprite, rgb);
            }
        }

        return quads;
    }

    private static void addQuads(MutableQuad[] from, TextureAtlasSprite[] sprites, List<BakedQuad> to,
        PipeFaceTex face) {
        MutableQuad copy = new MutableQuad();
        for (int i = 0; i < face.getCount(); i++) {
            int colour = face.getColour(i);
            int spriteIndex = face.getTexture(i);
            TextureAtlasSprite sprite = getSprite(sprites, spriteIndex);
            for (MutableQuad f : from) {
                if (f == null) {
                    continue;
                }
                copy.copyFrom(f);
                copy.setSprite(sprite);
                copy.texFromSprite(sprite);
                copy.colouri(colour);
                to.add(copy.toBakedItem());
            }
        }
    }

    /** Porting note: the actual crash here was {@code addQuads}/{@code addQuadsColoured} never calling {@code
     * MutableQuad#setSprite} - only {@code #texFromSprite} (which sets each vertex's UV coordinates, not the
     * quad-level {@code sprite} field {@link MutableQuad#toBaked} reads to build its {@code Material.Baked}).
     * Since {@code copy.copyFrom(f)} copies {@code f.sprite} (always {@code null} on the pure-geometry templates
     * in {@code QUADS_SAME}/{@code QUADS_DIFFERENT}/{@code QUADS_COLOUR}, which are never baked with a sprite of
     * their own), the quad's sprite field stayed permanently null regardless of what {@link #getSprite} returned
     * - fixed by adding the missing {@code copy.setSprite(sprite)} call at both sites.
     * <p>
     * Also defensively falls back to the atlas's own missing-sprite placeholder whenever {@code
     * sprites[spriteIndex]} is {@code null} - in principle every {@code PipeBaseModelGenStandard#SPRITES} entry
     * should already be a real, non-null sprite (or the atlas's own missing-sprite, see that class's
     * {@code onTextureStitchPre}), but {@code SpriteHolderRegistry#onTextureStitchPre} re-resolves every
     * registered sprite holder on *every* atlas's {@code TextureAtlasStitchedEvent} (particles/blocks/items/gui/
     * etc, a dozen-plus events per resource reload) with no atlas-id filtering, so a holder's cached sprite can
     * transiently be whatever the *last*-processed atlas resolved it to - a real but narrow timing gap, not
     * something to chase down further here. A crash from a single missing pixel is strictly worse than a visibly
     * wrong one, so this (and {@link #addQuadsColoured}) trade a possible momentary visual glitch for never
     * throwing during item rendering. */
    private static TextureAtlasSprite getSprite(TextureAtlasSprite[] sprites, int spriteIndex) {
        TextureAtlasSprite sprite;
        if (spriteIndex < 0 || spriteIndex >= sprites.length) {
            sprite = SpriteUtil.missingSprite();
        } else {
            sprite = sprites[spriteIndex];
        }
        return sprite == null ? SpriteUtil.missingSprite() : sprite;
    }

    private static void addQuadsColoured(MutableQuad[] from, List<BakedQuad> to, @Nullable TextureAtlasSprite sprite,
        int colour) {
        if (sprite == null) {
            // See getSprite's porting note - the colour-overlay SpriteHolder can transiently be unresolved.
            sprite = SpriteUtil.missingSprite();
        }
        for (MutableQuad f : from) {
            if (f == null) {
                continue;
            }
            MutableQuad copy = new MutableQuad(f);
            copy.setSprite(sprite);
            copy.texFromSprite(sprite);
            copy.colouri(colour);
            to.add(copy.toBakedItem());
        }
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        Item itemType = item.getItem();
        if (!(itemType instanceof IItemPipe pipeItem)) {
            return;
        }
        DyeColor colour = itemType instanceof ItemPipeHolder ? ItemPipeHolder.getColour(item) : null;
        getModel(pipeItem.getDefinition(), colour).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is built entirely in Java from the live PipeDefinition.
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
