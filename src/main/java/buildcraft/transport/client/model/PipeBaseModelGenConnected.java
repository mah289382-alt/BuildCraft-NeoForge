/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.model;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.google.common.collect.ImmutableList;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseTranslucentKey;

/** <b>Porting note:</b> {@code TextureMap} (1.12) → {@code TextureAtlas}, mirroring {@code IPipeBaseModelGen}'s
 * own already-fixed class javadoc - this class's {@code generateCutout} was already a 1.12-era TODO stub
 * (returning nothing, "Custom sprite creation + stitching" never implemented), so there's no deeper 1.12-API
 * usage here beyond the one renamed parameter type; the unused {@code sprites} field is leftover dead state from
 * that same unfinished original feature, left as-is rather than guessed at. */
public enum PipeBaseModelGenConnected implements IPipeBaseModelGen {
    INSTANCE;

    // Textures
    private static final Map<PipeDefinition, TextureAtlasSprite[]> sprites = new IdentityHashMap<>();

    @Override
    public void onTextureStitchPre(TextureAtlas map) {
        PipeBaseModelGenStandard.INSTANCE.onTextureStitchPre(map);

        // TODO: Custom sprite creation + stitching
    }

    @Override
    public TextureAtlasSprite[] getItemSprites(PipeDefinition def) {
        return PipeBaseModelGenStandard.INSTANCE.getItemSprites(def);
    }

    // Models

    @Override
    public List<BakedQuad> generateTranslucent(PipeBaseTranslucentKey key) {
        return PipeBaseModelGenStandard.INSTANCE.generateTranslucent(key);
    }

    @Override
    public List<BakedQuad> generateCutout(PipeBaseCutoutKey key) {
        return ImmutableList.of();
    }

}
