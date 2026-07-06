/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.DyeColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.phys.Vec3;


import buildcraft.api.core.render.ISprite;
import buildcraft.api.transport.EnumWirePart;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.model.MutableVertex;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.lib.misc.VecUtil;

import buildcraft.transport.tile.TilePipeHolder;
import buildcraft.transport.wire.EnumWireBetween;

/** <b>Porting note:</b> OpenGL display lists ({@code GlStateManager.glGenLists}/{@code glNewList}/{@code
 * GL11.glEndList}/{@code GlStateManager.callList}) don't exist any more at all - there is no GPU-side "compile
 * this draw call once, replay it cheaply forever" mechanism left to port to. The only thing actually worth
 * caching from the original {@code compileQuads} was the *CPU-side* per-quad shading bake (the {@code
 * multColourd} math, a function of the quad geometry and the wire's on/off light {@code level} alone) - so
 * {@link #bakeQuads} now does that bake once per {@code (part/between, colour, isOn)} key into a plain {@code
 * MutableQuad[]} (cached in {@link #wireRenderingCache}, a {@code Map} keyed exactly like the old GL-list-index
 * array, just holding baked quads instead of list handles), and {@link #renderWires} copies + repositions +
 * relights + draws those cached quads fresh every frame via {@code VertexConsumer} - cheap, since the expensive
 * shading math isn't redone. {@code BufferBuilder.tex(u, v)}/manual {@code sprite.getInterpU/V} calls in the old
 * {@code renderVertex} helper collapse into the already-existing {@code MutableVertex#render(VertexConsumer,
 * ISprite)} overload (confirmed by reading its real source - it already does exactly this sprite-UV remap
 * internally). {@code Level#getCombinedLight(BlockPos, int)} doesn't exist any more - confirmed the real modern
 * "packed combined light at a position, with a minimum block-light floor" helper is {@code
 * LaserRenderer_BC8#computeLightmap(double, double, double, int)} (the same already-established replacement
 * used by {@code PipeFlowRendererFluids}/{@code PipeFlowRendererItems}/{@code PipeBehaviourRendererStripes}),
 * called once here and then manually bit-shift-decomposed into 0-15 {@code blockLight}/{@code skyLight} levels
 * (still needed, since "powered" wires only override the block component) - the per-quad apply step is a plain
 * {@code MutableQuad#lighti(block, sky)} call, forcing {@code block = 15} (full bright) for "on" wires while
 * still passing the real {@code skyLight} through unchanged, exactly matching the original's {@code isOn ? 240
 * : blockLight} (sky always untouched) semantics. {@code RenderHelper.disableStandardItemLighting()}/{@code
 * GlStateManager.pushMatrix/translate/popMatrix/enableLighting}/the trailing {@code GL11.glColor3f}+{@code
 * GlStateManager.color} reset are all dropped entirely - none of that global GL state exists to manage any
 * more; positioning is per-quad ({@code MutableQuad#translated}) and colour/light are per-vertex, both already
 * self-contained. */

public class PipeWireRenderer {

    private static final Map<EnumWirePart, MutableQuad[]> partQuads = new EnumMap<>(EnumWirePart.class);
    private static final Map<EnumWireBetween, MutableQuad[]> betweenQuads = new EnumMap<>(EnumWireBetween.class);

    private static final Map<DyeColor, SpriteHolderRegistry.SpriteHolder> wireSprites =
        new EnumMap<>(DyeColor.class);

    /** Cache of baked (shaded) quads, keyed exactly like the old GL-list-index array was. */
    private static final Map<Integer, MutableQuad[]> wireRenderingCache = new HashMap<>();

    final static int WIRE_COUNT = EnumWirePart.VALUES.length * ColourUtil.COLOURS.length * 2;

    static {
        for (DyeColor color : DyeColor.values()) {
            wireSprites.put(color, SpriteHolderRegistry.getHolder("buildcrafttransport:wires/" + color.getName()));
        }

        for (EnumWirePart part : EnumWirePart.VALUES) {
            partQuads.put(part, getQuads(part));
        }
        for (EnumWireBetween part : EnumWireBetween.VALUES) {
            betweenQuads.put(part, getQuads(part));
        }
    }

    public static void clearWireCache() {
        wireRenderingCache.clear();
    }

    public static SpriteHolderRegistry.SpriteHolder getWireSprite(DyeColor colour) {
        return wireSprites.get(colour);
    }

    private static MutableQuad[] getQuads(EnumWirePart part) {
        MutableQuad[] quads = new MutableQuad[6];

        Vector3f center = new Vector3f(//
            0.5f + (part.x.getStep() * 4.51f / 16f), //
            0.5f + (part.y.getStep() * 4.51f / 16f), //
            0.5f + (part.z.getStep() * 4.51f / 16f) //
        );
        Vector3f radius = new Vector3f(1 / 32f, 1 / 32f, 1 / 32f);
        UvFaceData uvs = new UvFaceData();
        int off = func(part.x) * 4 + func(part.y) * 2 + func(part.z);
        uvs.minU = off / 16f;
        uvs.maxU = (off + 1) / 16f;
        uvs.minV = 0;
        uvs.maxV = 1 / 16f;
        for (Direction face : Direction.values()) {
            quads[face.ordinal()] = ModelUtil.createFace(face, center, radius, uvs);
        }
        return quads;
    }

    private static int func(Direction.AxisDirection dir) {
        return dir == AxisDirection.POSITIVE ? 1 : 0;
    }

    private static MutableQuad[] getQuads(EnumWireBetween between) {
        // 4 rather than 6 -- don't render the end caps
        MutableQuad[] quads = new MutableQuad[4];

        int i = 0;

        Vec3 center;
        Vec3 radius;

        boolean ax = between.mainAxis == Axis.X;
        boolean ay = between.mainAxis == Axis.Y;
        boolean az = between.mainAxis == Axis.Z;

        if (between.to == null) {
            double cL = 0.5f - 4.51f / 16f;
            double cU = 0.5f + 4.51f / 16f;
            center = new Vec3(//
                ax ? 0.5f : (between.xy ? cU : cL), //
                ay ? 0.5f : ((ax ? between.xy : between.yz) ? cU : cL), //
                az ? 0.5f : (between.yz ? cU : cL) //
            );
            double rC = 4.01f / 16f;
            double rN = 1f / 16f / 2;
            radius = new Vec3(//
                ax ? rC : rN, //
                ay ? rC : rN, //
                az ? rC : rN //
            );
        } else {// we are a connection
            double cL = (8 - 4.51) / 16;
            double cU = (8 + 4.51) / 16;
            radius = new Vec3(//
                ax ? 2.99 / 32 : 1 / 32.0, //
                ay ? 2.99 / 32 : 1 / 32.0, //
                az ? 2.99 / 32 : 1 / 32.0 //
            );
            center = new Vec3(//
                ax ? (0.5 + 6.505 / 16 * between.to.getStepX()) : (between.xy ? cU : cL), //
                ay ? (0.5 + 6.505 / 16 * between.to.getStepY()) : ((ax ? between.xy : between.yz) ? cU : cL), //
                az ? (0.5 + 6.505 / 16 * between.to.getStepZ()) : (between.yz ? cU : cL) //
            );
        }

        UvFaceData uvBase = new UvFaceData();
        uvBase.minU = (float) VecUtil.getValue(center.subtract(radius), between.mainAxis);
        uvBase.maxU = (float) VecUtil.getValue(center.add(radius), between.mainAxis);
        uvBase.minV = 0;
        uvBase.maxV = 1 / 16f;

        Vector3fc centerFloat = VecUtil.convertFloat(center);
        Vector3fc radiusFloat = VecUtil.convertFloat(radius);

        for (Direction face : Direction.values()) {
            if (face.getAxis() == between.mainAxis) {
                continue;
            }
            UvFaceData uvs = new UvFaceData(uvBase);

            Axis aAxis = between.mainAxis;
            Axis fAxis = face.getAxis();
            boolean fPositive = face.getAxisDirection() == AxisDirection.POSITIVE;

            int rotations = 0;
            boolean swapU = false;
            boolean swapV = false;

            if (aAxis == Axis.X) {
                swapV = fPositive;
            } else if (aAxis == Axis.Y) {
                rotations = 1;
                swapU = (fAxis == Axis.X) != fPositive;
                swapV = fAxis == Axis.Z;
            } else {// aAxis == Axis.Z
                if (fAxis == Axis.Y) {
                    rotations = 1;
                }
                swapU = face == Direction.DOWN;
                swapV = face != Direction.EAST;
            }

            if (swapU) {
                float t = uvs.minU;
                uvs.minU = uvs.maxU;
                uvs.maxU = t;
            }
            if (swapV) {
                float t = uvs.minV;
                uvs.minV = uvs.maxV;
                uvs.maxV = t;
            }

            MutableQuad quad = ModelUtil.createFace(face, centerFloat, radiusFloat, uvs);
            if (rotations > 0) quad.rotateTextureUp(rotations);
            quads[i++] = quad;
        }
        return quads;
    }

    /** Bakes the per-quad shading for a given on/off light {@code level} - the one part of the old {@code
     * compileQuads}/{@code renderQuads} pair that's actually worth caching, since it's a pure function of the
     * source geometry and {@code level} alone. The {@code vOffset} row-select (picking which of the 16 light
     * rows in the wire's sprite sheet to sample) is baked directly into each vertex's V coordinate here too,
     * so the cached result can be rendered with a plain {@code sprite}-aware vertex render at draw time. */
    private static MutableQuad[] bakeQuads(MutableQuad[] quads, int level) {
        float vOffset = (level & 0xF) / 16f;
        MutableQuad[] baked = new MutableQuad[quads.length];
        for (int i = 0; i < quads.length; i++) {
            MutableQuad q = new MutableQuad(quads[i]);
            if (q.getFace() != Direction.UP && level != 15) {
                float shade = 1 - q.getCalculatedDiffuse();
                shade = shade * (15 - level) / 15;
                shade = 1 - shade;
                q.multColourd(shade);
            }
            offsetV(q, vOffset);
            baked[i] = q;
        }
        return baked;
    }

    private static void offsetV(MutableQuad q, float vOffset) {
        q.vertex_0.tex_v += vOffset;
        q.vertex_1.tex_v += vOffset;
        q.vertex_2.tex_v += vOffset;
        q.vertex_3.tex_v += vOffset;
    }

    private static void renderQuads(MutableQuad[] bakedQuads, ISprite sprite, double x, double y, double z,
        int block, int sky, VertexConsumer vc) {
        for (MutableQuad q : bakedQuads) {
            MutableQuad copy = new MutableQuad(q);
            copy.translated(x, y, z);
            copy.lighti(block, sky);
            renderVertexWithSprite(copy.vertex_0, sprite, vc);
            renderVertexWithSprite(copy.vertex_1, sprite, vc);
            renderVertexWithSprite(copy.vertex_2, sprite, vc);
            renderVertexWithSprite(copy.vertex_3, sprite, vc);
        }
    }

    private static void renderVertexWithSprite(MutableVertex vertex, ISprite sprite, VertexConsumer vc) {
        vc.addVertex(vertex.position_x, vertex.position_y, vertex.position_z)
            .setColor(vertex.colour_r & 0xFF, vertex.colour_g & 0xFF, vertex.colour_b & 0xFF, vertex.colour_a & 0xFF)
            .setUv((float) sprite.getInterpU(vertex.tex_u), (float) sprite.getInterpV(vertex.tex_v))
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(vertex.light_sky << 4, vertex.light_block << 4)
            .setNormal(vertex.normal_x, vertex.normal_y, vertex.normal_z);
    }

    private static int getIndex(EnumWirePart part, DyeColor colour, boolean isOn) {
        return part.ordinal() * 32 + colour.ordinal() * 2 + (isOn ? 1 : 0);
    }

    private static int getIndex(EnumWireBetween bet, DyeColor colour, boolean isOn) {
        return WIRE_COUNT + bet.ordinal() * 32 + colour.ordinal() * 2 + (isOn ? 1 : 0);
    }

    public static void renderWires(TilePipeHolder pipe, double x, double y, double z) {
        BlockPos pos = pipe.getPipePos();
        int combinedLight = LaserRenderer_BC8.computeLightmap(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0);
        int blockLight = (combinedLight >> 4) & 0xF;
        int skyLight = (combinedLight >> 20) & 0xF;

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer vc = bufferSource.getBuffer(renderType);

        for (Map.Entry<EnumWirePart, DyeColor> partColor : pipe.getWireManager().parts.entrySet()) {
            EnumWirePart part = partColor.getKey();
            DyeColor color = partColor.getValue();
            boolean isOn = pipe.wireManager.isPowered(part);
            int idx = getIndex(part, color, isOn);
            MutableQuad[] baked =
                wireRenderingCache.computeIfAbsent(idx, k -> bakeQuads(partQuads.get(part), isOn ? 15 : 0));
            ISprite sprite = wireSprites.get(color);
            renderQuads(baked, sprite, x, y, z, isOn ? 15 : blockLight, skyLight, vc);
        }
        for (Map.Entry<EnumWireBetween, DyeColor> betweenColor : pipe.getWireManager().betweens.entrySet()) {
            EnumWireBetween between = betweenColor.getKey();
            DyeColor color = betweenColor.getValue();
            boolean isOn = pipe.wireManager.isPowered(between.parts[0]);
            int idx = getIndex(between, color, isOn);
            MutableQuad[] baked =
                wireRenderingCache.computeIfAbsent(idx, k -> bakeQuads(betweenQuads.get(between), isOn ? 15 : 0));
            ISprite sprite = wireSprites.get(color);
            renderQuads(baked, sprite, x, y, z, isOn ? 15 : blockLight, skyLight, vc);
        }

        bufferSource.endBatch(renderType);
    }

    public static void init() {
        // make sure static runs
    }
}
