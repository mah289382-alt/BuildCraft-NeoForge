/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render.fluid;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.lib.client.model.MutableVertex;
import buildcraft.lib.fluid.BCFluidType;
import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.misc.RenderUtil;
import buildcraft.lib.misc.SpriteUtil;
import buildcraft.lib.misc.VecUtil;

/**
 * Can render 3D fluid cuboids, up to 1x1x1 in size. Note that they *must* be contained within the
 * 1x1x1 block space. Not thread safe — uses static fields, call only from the main client thread.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21):</b>
 * <ul>
 *   <li>{@code net.minecraftforge.fluids.Fluid} → {@code net.minecraft.world.level.material.Fluid}</li>
 *   <li>{@code FluidRegistry} removed — iterate {@code BuiltInRegistries.FLUID} instead</li>
 *   <li>{@code Fluid.getName()} → {@code BuiltInRegistries.FLUID.getKey(fluid).toString()}</li>
 *   <li>{@code Fluid.isGaseous()} → {@code fluid.getFluidType().isLighterThanAir()}</li>
 *   <li>{@code Fluid.getColor()} → no standard API; BC's FluidManager must supply tint</li>
 *   <li>{@code TextureMap} → {@code TextureAtlas}; sprite registration via {@code RegisterSpriteSourcesEvent}</li>
 *   <li>{@code sprite.getInterpolatedU/V()} → {@code sprite.getU/V()}</li>
 *   <li>{@code FluidStack.amount} (private) → {@code FluidStack.getAmount()}</li>
 *   <li>{@code Tesselator.getBuffer().begin()} → {@code Tesselator.begin(Mode, Format)}</li>
 *   <li>{@code onTextureStitchPre/Post} stubbed — sprite registration uses new event system</li>
 *   <li>The old manual sprite-cache ({@code registerFluidSprite}, populated by a {@code FluidManager} call that
 *       never actually existed) is gone. {@link #getFluidSprite(FluidSpriteType, Fluid)} now resolves sprites
 *       directly and lazily from {@link BCFluidType#getStillTexture()}/{@link BCFluidType#getFlowTexture()}.
 *       Those are the same {@code Identifier}s {@code FluidManager} already registers into the blocks atlas
 *       via {@code RegisterFluidModelsEvent}, so there's nothing to keep in sync with texture-stitch timing
 *       anymore.</li>
 * </ul>
 */

public class FluidRenderer {

    public static final MutableVertex vertex = new MutableVertex();
    private static final boolean[] DEFAULT_FACES = { true, true, true, true, true, true };

    private static final Map<String, Integer> fluidAvgColours = new HashMap<>();

    // Cached fields that prevent lots of arguments on most methods
    private static VertexConsumer bb;
    private static TextureAtlasSprite sprite;
    private static TexMap texmap;
    private static boolean invertU, invertV;
    private static double xTexDiff, yTexDiff, zTexDiff;

    static {
        vertex.lighti(0xF, 0xF);
    }

    /** No-op: sprites are now resolved live from {@link BCFluidType} rather than cached here, so there's
     * nothing to clear on re-stitch. Kept only so {@code BCLibEventDist}'s texture-stitch listener (which calls
     * this defensively) keeps compiling if it's ever wired in. */
    public static void onTextureStitchPre() {
        // Intentionally empty - see class Javadoc porting note.
    }

    /** No-op: average-colour computation now happens per-fluid via {@link #computeAndRegisterAverageColour},
     * called from {@code FluidManager}'s own {@code TextureAtlasStitchedEvent} listener (which owns the list
     * of registered fluids) rather than from here. Kept so {@code BCLibEventDist}'s listener keeps compiling. */
    public static void onTextureStitchPost() {
        // Intentionally empty - see class Javadoc porting note.
    }

    /** Registers an average colour for a fluid. */
    public static void registerFluidColour(Fluid fluid, int argb) {
        fluidAvgColours.put(BuiltInRegistries.FLUID.getKey(fluid).toString(), argb);
    }

    /** Computes the given fluid's still texture's average colour and registers it. Intended to be called once
     * per registered fluid, right after texture stitching completes (when every sprite is guaranteed to be
     * resolvable) - see {@code FluidManager}'s {@code TextureAtlasStitchedEvent} listener.
     *
     * <p><b>Porting note:</b> 1.12 had no equivalent of this - it read pixels directly off the bound GL texture
     * via a frame buffer readback, which has no 1.21 equivalent. {@link TextureAtlasSprite#contents()}'s {@link
     * net.minecraft.client.renderer.texture.SpriteContents#getOriginalImage()} (a {@code NativeImage}) is the
     * modern way to get at a stitched sprite's actual pixel data, so this samples that directly instead. */
    public static void computeAndRegisterAverageColour(Fluid fluid) {
        TextureAtlasSprite sprite = getFluidSprite(FluidSpriteType.STILL, fluid);
        registerFluidColour(fluid, computeAverageColour(sprite));
    }

    private static int computeAverageColour(TextureAtlasSprite sprite) {
        NativeImage image = sprite.contents().getOriginalImage();
        int width = image.getWidth();
        int height = image.getHeight();
        long r = 0, g = 0, b = 0, count = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = image.getPixel(x, y);
                if (ARGB.alpha(pixel) == 0) {
                    continue;
                }
                r += ARGB.red(pixel);
                g += ARGB.green(pixel);
                b += ARGB.blue(pixel);
                count++;
            }
        }
        if (count == 0) {
            return 0xFF_FF_FF_FF;
        }
        return ARGB.color(255, (int) (r / count), (int) (g / count), (int) (b / count));
    }

    public static void renderFluid(
        FluidSpriteType type, FluidStack fluid, int cap, Vec3 min, Vec3 max, VertexConsumer bbIn, boolean[] sideRender
    ) {
        renderFluid(type, fluid, fluid == null ? 0 : fluid.getAmount(), cap, min, max, bbIn, sideRender);
    }

    public static void renderFluid(
        FluidSpriteType type, FluidStack fluid, double amount, double cap, Vec3 min, Vec3 max, VertexConsumer bbIn,
        boolean[] sideRender
    ) {
        if (fluid == null || amount <= 0) {
            return;
        }
        ProfilerFiller prof = Profiler.get();
        prof.push("fluid");
        if (sideRender == null) {
            sideRender = DEFAULT_FACES;
        }

        double height = Mth.clamp(amount / cap, 0, 1);
        final Vec3 realMin, realMax;
        if (fluid.getFluid().getFluidType().isLighterThanAir()) {
            realMin = VecUtil.replaceValue(min, Axis.Y, MathUtil.interp(1 - height, min.y, max.y));
            realMax = max;
        } else {
            realMin = min;
            realMax = VecUtil.replaceValue(max, Axis.Y, MathUtil.interp(height, min.y, max.y));
        }

        bb = bbIn;

        if (type == null) {
            type = FluidSpriteType.STILL;
        }
        sprite = getFluidSprite(type, fluid);

        final double xs = realMin.x, ys = realMin.y, zs = realMin.z;
        final double xb = realMax.x, yb = realMax.y, zb = realMax.z;

        if (type == FluidSpriteType.FROZEN) {
            xTexDiff = min.x > 1 || min.x < 0 ? Math.floor(min.x) : 0;
            yTexDiff = min.y > 1 || min.y < 0 ? Math.floor(min.y) : 0;
            zTexDiff = min.z > 1 || min.z < 0 ? Math.floor(min.z) : 0;
        } else {
            xTexDiff = 0;
            yTexDiff = 0;
            zTexDiff = 0;
        }

        // No standard color API in 1.21 NeoForge; use stored average or white
        int colour = fluidAvgColours.getOrDefault(
            BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), 0xFF_FF_FF_FF
        );
        vertex.colouri(RenderUtil.swapARGBforABGR(colour));

        texmap = TexMap.XZ;
        invertU = false;
        invertV = false;
        if (sideRender[Direction.UP.ordinal()]) {
            quad(xs, yb, zb, xb, yb, zb, xb, yb, zs, xs, yb, zs);
        }

        if (sideRender[Direction.DOWN.ordinal()]) {
            quad(xs, ys, zs, xb, ys, zs, xb, ys, zb, xs, ys, zb);
        }

        texmap = TexMap.ZY;
        if (sideRender[Direction.WEST.ordinal()]) {
            quad(xs, ys, zs, xs, ys, zb, xs, yb, zb, xs, yb, zs);
        }

        if (sideRender[Direction.EAST.ordinal()]) {
            quad(xb, yb, zs, xb, yb, zb, xb, ys, zb, xb, ys, zs);
        }

        texmap = TexMap.XY;
        if (sideRender[Direction.NORTH.ordinal()]) {
            quad(xs, yb, zs, xb, yb, zs, xb, ys, zs, xs, ys, zs);
        }

        if (sideRender[Direction.SOUTH.ordinal()]) {
            quad(xs, ys, zb, xb, ys, zb, xb, yb, zb, xs, yb, zb);
        }

        sprite = null;
        texmap = null;
        bb = null;
        prof.pop();
    }

    public static TextureAtlasSprite getFluidSprite(FluidSpriteType type, FluidStack fluid) {
        return getFluidSprite(type, fluid.getFluid());
    }

    /** Porting note: resolves the sprite live from {@link BCFluidType#getStillTexture()}/{@link
     * BCFluidType#getFlowTexture()} rather than a separately-maintained cache (see this class's Javadoc).
     * Those identifiers are the same ones {@code FluidManager} registers into the blocks atlas via {@code
     * RegisterFluidModelsEvent}. That means this stays correct automatically across texture-pack reloads,
     * with nothing to manually keep in sync.
     *
     * <p>{@link FluidSpriteType#FROZEN} has no separate registered texture of its own (per that enum
     * constant's own Javadoc, it's meant to be a doubled/repeating variant of {@code STILL} rather than a
     * distinct file). Generating that dynamically would need a custom sprite source, so this just falls back
     * to the still texture rather than guessing at one. */
    public static TextureAtlasSprite getFluidSprite(FluidSpriteType type, Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return SpriteUtil.missingSprite();
        }
        if (fluid.getFluidType() instanceof BCFluidType bcType) {
            Identifier texture = type == FluidSpriteType.FLOWING ? bcType.getFlowTexture() : bcType.getStillTexture();
            if (texture != null) {
                return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(texture);
            }
        }
        return SpriteUtil.missingSprite();
    }

    public static int getAverageFluidColour(Fluid fluid) {
        return fluidAvgColours.getOrDefault(BuiltInRegistries.FLUID.getKey(fluid).toString(), -1);
    }

    private static void vertex(double x, double y, double z) {
        vertex.positiond(x, y, z);
        texmap.apply(x - xTexDiff, y - yTexDiff, z - zTexDiff);
        vertex.render(bb);
    }

    /** Submits one quad as 4 vertices, in the order the 6 face blocks in {@link #renderFluid} each need -
     * pulled out since all 6 of those blocks were otherwise identical aside from the corner coordinates. */
    private static void quad(
        double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
        double x3, double y3, double z3
    ) {
        vertex(x0, y0, z0);
        vertex(x1, y1, z1);
        vertex(x2, y2, z2);
        vertex(x3, y3, z3);
    }

    /** Fills the given GUI region with the fluid's still texture, tiled in 16x16 cells (matching the size the
     * texture is authored at). Ignores {@link FluidStack#getAmount()} - callers (see {@code GuiUtil#drawFluid})
     * are expected to have already shrunk the region to the fraction they want filled.
     *
     * <p><b>Porting note:</b> 1.12's approach used {@code Tesselator.getBuffer().begin()} directly; that whole
     * immediate-mode API is gone. {@link GuiGraphicsExtractor#blitSprite(com.mojang.blaze3d.pipeline.RenderPipeline,
     * TextureAtlasSprite, int, int, int, int)} is the modern equivalent for a single sprite-sized blit. This
     * tiles the fluid region with one such call per 16x16 cell. Edge cells narrower/shorter than 16 get
     * stretched slightly to fit - the same minor approximation vanilla's own GUI bars make at their edges. */
    public static void drawFluidForGui(
        GuiGraphicsExtractor graphics, FluidStack fluid, double startX, double startY, double endX, double endY
    ) {
        if (fluid == null || fluid.isEmpty()) {
            return;
        }
        TextureAtlasSprite spr = getFluidSprite(FluidSpriteType.STILL, fluid);

        int x0 = Mth.floor(Math.min(startX, endX));
        int x1 = Mth.ceil(Math.max(startX, endX));
        int y0 = Mth.floor(Math.min(startY, endY));
        int y1 = Mth.ceil(Math.max(startY, endY));

        for (int tileY = y0; tileY < y1; tileY += 16) {
            int tileHeight = Math.min(16, y1 - tileY);
            for (int tileX = x0; tileX < x1; tileX += 16) {
                int tileWidth = Math.min(16, x1 - tileX);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, spr, tileX, tileY, tileWidth, tileHeight);
            }
        }
    }

    /**
     * Maps a position axis to a texture co-ord axis.
     * XY → X=U, Y=V; XZ → X=U, Z=V; ZY → Z=U, Y=V
     */
    private enum TexMap {
        XY(true, true),
        XZ(true, false),
        ZY(false, true);

        private final boolean ux;
        private final boolean vy;

        TexMap(boolean ux, boolean vy) {
            this.ux = ux;
            this.vy = vy;
        }

        private void apply(double x, double y, double z) {
            double realU = ux ? x : z;
            double realV = vy ? y : z;
            if (invertU) realU = 1 - realU;
            if (invertV) realV = 1 - realV;
            // sprite.getU/V take a 0-1 range in 1.21 (was 0-16 via getInterpolatedU/V in 1.12).
            vertex.texf(sprite.getU((float) realU), sprite.getV((float) realV));
        }
    }

    public record TankSize(Vec3 min, Vec3 max) {
        public TankSize(int sx, int sy, int sz, int ex, int ey, int ez) {
            this(new Vec3(sx, sy, sz).scale(1 / 16.0), new Vec3(ex, ey, ez).scale(1 / 16.0));
        }

        public TankSize shrink(double by) {
            return shrink(by, by, by);
        }

        public TankSize shrink(double x, double y, double z) {
            return new TankSize(min.add(x, y, z), max.subtract(x, y, z));
        }

        public TankSize shrink(Vec3 by) {
            return shrink(by.x, by.y, by.z);
        }

        public TankSize rotateY() {
            Vec3 _min = rotateY(min);
            Vec3 _max = rotateY(max);
            return new TankSize(VecUtil.min(_min, _max), VecUtil.max(_min, _max));
        }

        private static Vec3 rotateY(Vec3 vec) {
            return new Vec3(1 - vec.z, vec.y, vec.x);
        }
    }
}
