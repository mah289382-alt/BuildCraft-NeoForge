/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.model;

import java.util.List;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.config.DetailedConfigOption;

import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseTranslucentKey;

/** <b>Porting note:</b> {@code TextureMap} (1.12) → {@code net.minecraft.client.renderer.texture.TextureAtlas}
 * (confirmed real rename, already used this way by the already-ported {@code SpriteHolderRegistry}) - matches
 * {@link #onTextureStitchPre}'s now-renamed parameter type. Note there is no Pre-stitch event left to actually
 * call this from any more (see {@code BCTransportSprites}'s class javadoc) - this interface method itself is
 * just kept type-correct for whichever implementer is fixed next ({@code PipeBaseModelGenStandard}/{@code
 * PipeBaseModelGenConnected}, still on the removed 1.12 {@code TextureMap}/{@code TextureAtlasSprite}-mutation
 * APIs - a separate, larger gap tracked alongside {@code task_9e3ed205}). */
public interface IPipeBaseModelGen {
    DetailedConfigOption OPTION_INSIDE_COLOUR_MULT = new DetailedConfigOption("render.pipe.misc.inside.shade", "0.725");

    List<BakedQuad> generateCutout(PipeBaseCutoutKey key);

    List<BakedQuad> generateTranslucent(PipeBaseTranslucentKey key);

    TextureAtlasSprite[] getItemSprites(PipeDefinition def);

    void onTextureStitchPre(TextureAtlas map);
}
