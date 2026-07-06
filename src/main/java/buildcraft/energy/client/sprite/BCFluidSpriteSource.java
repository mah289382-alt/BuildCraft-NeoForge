/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy.client.sprite;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;


import org.slf4j.Logger;

/** <b>Porting note:</b> 1.12's {@code AtlasSpriteFluid}/{@code AtlasSpriteSwappable} did this same per-pixel
 * duotone recolour by extending {@code TextureAtlasSprite} directly and overriding low-level methods
 * ({@code load}/{@code generateMipmaps}/{@code getFrameTextureData}) to swap in hand-recoloured pixel data and
 * re-upload it to the GPU at runtime - none of that internal {@code TextureAtlasSprite} machinery exists in this
 * MC version (sprites are produced by the data-driven {@link SpriteSource} pipeline instead, loaded once per
 * atlas reload, not swapped at runtime). This is the modern equivalent: a custom {@link SpriteSource} (registered
 * via NeoForge's {@code RegisterSpriteSourcesEvent}, declared per-instance in an {@code atlases/blocks.json} sprite
 * source list, one entry per fluid variant - see {@code FluidManager}/{@code BCEnergyFluids} for where the
 * per-fluid {@code colourLight}/{@code colourDark} values come from) that reads a shared grayscale base texture
 * ({@code source}) and bakes a new, recoloured {@link SpriteContents} under a new name ({@code sprite}) by
 * applying the exact same per-pixel duotone interpolation the original {@code recolourPixel}/{@code
 * recolourSubPixel} did, just via {@link NativeImage#mappedCopy} and {@link ARGB} instead of raw bit-shifting on a
 * live {@code TextureAtlasSprite}'s internal frame buffer. */

public record BCFluidSpriteSource(Identifier source, Identifier sprite, int colourLight, int colourDark) implements SpriteSource {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final MapCodec<BCFluidSpriteSource> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
            Identifier.CODEC.fieldOf("source").forGetter(BCFluidSpriteSource::source),
            Identifier.CODEC.fieldOf("sprite").forGetter(BCFluidSpriteSource::sprite),
            Codec.INT.fieldOf("colour_light").forGetter(BCFluidSpriteSource::colourLight),
            Codec.INT.fieldOf("colour_dark").forGetter(BCFluidSpriteSource::colourDark)
        ).apply(i, BCFluidSpriteSource::new)
    );

    @Override
    public void run(ResourceManager resourceManager, SpriteSource.Output output) {
        Identifier fullSourceId = TEXTURE_ID_CONVERTER.idToFile(source);
        Optional<Resource> resource = resourceManager.getResource(fullSourceId);
        if (resource.isEmpty()) {
            LOGGER.warn("[buildcraft] Missing fluid recolour source sprite: {}", fullSourceId);
            return;
        }
        output.add(sprite, loader -> bake(resource.get(), fullSourceId));
    }

    private SpriteContents bake(Resource resource, Identifier fullSourceId) {
        try (InputStream is = resource.open()) {
            NativeImage base = NativeImage.read(is);
            try {
                NativeImage recoloured = base.mappedCopy(argb -> recolourPixel(argb, colourLight, colourDark));
                return new SpriteContents(sprite, new FrameSize(recoloured.getWidth(), recoloured.getHeight()), recoloured);
            } finally {
                base.close();
            }
        } catch (IOException e) {
            LOGGER.warn("[buildcraft] Unable to load fluid recolour source sprite: {}", fullSourceId, e);
            return null;
        }
    }

    /** Faithful port of 1.12's {@code AtlasSpriteFluid#recolourPixel}/{@code recolourSubPixel}: each output
     * channel is interpolated between the corresponding {@code dark}/{@code light} channel using the source
     * pixel's own same-channel value as the blend factor (works because the source texture is grayscale, so
     * R≈G≈B at every pixel - using each channel as its own blend amount is equivalent to using luminance). Alpha
     * is forced fully opaque, matching the original (which also hardcoded {@code a = 0xFF}). */
    private static int recolourPixel(int srcArgb, int light, int dark) {
        int dataR = ARGB.red(srcArgb), dataG = ARGB.green(srcArgb), dataB = ARGB.blue(srcArgb);
        int lightR = ARGB.red(light), lightG = ARGB.green(light), lightB = ARGB.blue(light);
        int darkR = ARGB.red(dark), darkG = ARGB.green(dark), darkB = ARGB.blue(dark);
        int r = (darkR * (256 - dataR) + lightR * dataR) / 256;
        int g = (darkG * (256 - dataG) + lightG * dataG) / 256;
        int b = (darkB * (256 - dataB) + lightB * dataB) / 256;
        return ARGB.color(0xFF, r, g, b);
    }

    @Override
    public MapCodec<BCFluidSpriteSource> codec() {
        return MAP_CODEC;
    }
}
