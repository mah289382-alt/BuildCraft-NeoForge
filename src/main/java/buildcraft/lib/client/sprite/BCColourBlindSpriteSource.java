/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.sprite;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;


import buildcraft.lib.BCLibConfig;

/** <b>Porting note:</b> 1.12's {@code AtlasSpriteSwappable}/{@code AtlasSpriteVariants} extended {@code
 * TextureAtlasSprite} directly and overrode low-level methods to support swapping which underlying texture a
 * sprite resolved to <i>without a full atlas reload</i> (used for colour-blind mode) - none of that internal
 * {@code TextureAtlasSprite} machinery exists in this MC version (see {@code BCFluidSpriteSource}'s class
 * javadoc for the same story on the fluid-recolouring side). Checked whether the "instant, no-reload" half of
 * that feature is actually load-bearing: {@code BCLibConfig.colourBlindMode} is currently only ever set once,
 * from the config file at startup ({@code BCCoreConfig.java}) - there's no in-game toggle anywhere in this
 * codebase that would need a <i>live</i> swap. So a plain {@link SpriteSource} that picks the right variant once
 * per atlas build/reload (the normal, supported way for a resource-pack-driven setting to take effect) preserves
 * every actually-used behaviour. {@code createForConfig(Identifier)}'s callers ({@code ModelHolderRegistry}/
 * {@code SpriteHolderRegistry}/{@code PipeBaseModelGenStandard}) no longer need any special method at all -
 * once a {@code _cb} variant is declared via this source in {@code atlases/blocks.json}, looking up the sprite
 * by its normal name through the standard atlas/texture-getter resolves to the colour-blind variant
 * transparently when {@code colourBlindMode} is set. Those three callers have their own separate, deeper,
 * already-flagged issues (1.12 {@code TextureMap}/{@code Loader}/{@code LoaderState} APis) - not fixed here. */

public record BCColourBlindSpriteSource(Identifier sprite) implements SpriteSource {
    public static final MapCodec<BCColourBlindSpriteSource> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
            Identifier.CODEC.fieldOf("sprite").forGetter(BCColourBlindSpriteSource::sprite)
        ).apply(i, BCColourBlindSpriteSource::new)
    );

    @Override
    public void run(ResourceManager resourceManager, SpriteSource.Output output) {
        Identifier normal = sprite;
        Identifier colourBlind = Identifier.fromNamespaceAndPath(sprite.getNamespace(), sprite.getPath() + "_cb");

        Identifier chosen = BCLibConfig.colourBlindMode ? colourBlind : normal;
        Optional<Resource> resource = resourceManager.getResource(TEXTURE_ID_CONVERTER.idToFile(chosen));
        if (resource.isEmpty() && BCLibConfig.colourBlindMode) {
            // No dedicated colour-blind variant for this sprite - fall back to the normal texture.
            resource = resourceManager.getResource(TEXTURE_ID_CONVERTER.idToFile(normal));
        }
        if (resource.isPresent()) {
            // Always output under the normal name, so every caller can keep looking sprites up by their
            // ordinary identifier without knowing about colour-blind variants at all.
            output.add(normal, resource.get());
        }
    }

    @Override
    public MapCodec<BCColourBlindSpriteSource> codec() {
        return MAP_CODEC;
    }
}
