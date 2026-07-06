/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.sprite;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;


/** <b>Porting note:</b> 1.12's {@code ModelLoader.White.INSTANCE} was a reserved atlas sprite, guaranteed to
 * always be a flat white 1x1 pixel, that any code could use to render a solid tinted colour while still going
 * through the normal lit block-atlas pipeline (no equivalent reserved singleton exists in this MC version's
 * data-driven {@link SpriteSource} pipeline - see {@code AddonDefaultRenderer}/{@code RenderPartCube}/{@code
 * VariablePartLed} for the three call sites that needed it). Unlike {@code BCFluidSpriteSource}/{@code
 * BCColourBlindSpriteSource}, this source needs no backing resource-pack texture at all - it bakes a flat white
 * {@link SpriteContents} directly from an in-memory {@link NativeImage}, so the same single instance (declared
 * once in {@code assets/buildcraft/atlases/blocks.json}) always produces the sprite, regardless of resource
 * pack. */

public record BCWhiteSpriteSource(Identifier sprite) implements SpriteSource {
    public static final MapCodec<BCWhiteSpriteSource> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
            Identifier.CODEC.fieldOf("sprite").forGetter(BCWhiteSpriteSource::sprite)
        ).apply(i, BCWhiteSpriteSource::new)
    );

    @Override
    public void run(ResourceManager resourceManager, SpriteSource.Output output) {
        output.add(sprite, loader -> bake());
    }

    private SpriteContents bake() {
        NativeImage image = new NativeImage(NativeImage.Format.RGBA, 1, 1, false);
        image.setPixel(0, 0, 0xFFFFFFFF);
        return new SpriteContents(sprite, new FrameSize(1, 1), image);
    }

    @Override
    public MapCodec<BCWhiteSpriteSource> codec() {
        return MAP_CODEC;
    }
}
