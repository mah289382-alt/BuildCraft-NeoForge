/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.sprite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;


import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;
import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.resource.DataMetadataSection;
import buildcraft.lib.client.resource.MetadataLoader;
import buildcraft.lib.misc.SpriteUtil;


public class SpriteHolderRegistry {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.sprite.holder");

    private static final Map<Identifier, SpriteHolder> HOLDER_MAP = new HashMap<>();

    public static SpriteHolder getHolder(Identifier location) {
        if (!HOLDER_MAP.containsKey(location)) {
            HOLDER_MAP.put(location, new SpriteHolder(location));
            if (DEBUG) {
                BCLog.logger.info("[lib.sprite.holder] Created a new sprite holder for " + location);
            }
        } else if (DEBUG) {
            BCLog.logger.info("[lib.sprite.holder] Returned existing sprite holder for " + location);
        }
        return HOLDER_MAP.get(location);
    }

    public static SpriteHolder getHolder(String location) {
        return getHolder(Identifier.parse(location));
    }

    public static void onTextureStitchPre(TextureAtlas map) {
        for (SpriteHolder holder : HOLDER_MAP.values()) {
            holder.onTextureStitchPre(map);
        }
    }

    /** Debug export of the block atlas texture. Not usable in 1.21 — GpuTexture model has no raw GL texture ID. */
    public static void exportTextureMap() {
        // TODO: reimplement using GpuTexture/RenderSystem APIs when/if needed for debugging
    }

    public static void onTextureStitchPost() {
        if (DEBUG) {
            BCLog.logger.info("[lib.sprite.holder] List of registered sprites:");
            List<Identifier> locations = new ArrayList<>(HOLDER_MAP.keySet());
            locations.sort(Comparator.comparing(Identifier::toString));

            TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            TextureAtlasSprite missing = atlas.missingSprite();

            for (Identifier r : locations) {
                SpriteHolder sprite = HOLDER_MAP.get(r);
                TextureAtlasSprite stitched = sprite.sprite;
                String status = "  ";
                if (stitched == null) {
                    status += "(Sprite was registered too late)";
                } else if (missing.getU0() == stitched.getU0() && missing.getV0() == stitched.getV0()) {
                    status += "(Sprite did not exist in a resource pack)";
                }

                BCLog.logger.info("  - " + r + status);
            }
            BCLog.logger.info("[lib.sprite.holder] Total of " + HOLDER_MAP.size() + " sprites");
        }
    }

    /** Holds a reference to a {@link TextureAtlasSprite} that is automatically refreshed when the resource packs are
     * reloaded. As such you should store this in a static final field in a client-side class, and make sure that the
     * class is initialised before init. */

    public static class SpriteHolder implements ISprite {
        public final Identifier spriteLocation;
        private TextureAtlasSprite sprite;
        private DataMetadataSection extraData = null;
        private boolean hasCalled = false;

        private SpriteHolder(Identifier spriteLocation) {
            this.spriteLocation = spriteLocation;
        }

        protected void onTextureStitchPre(TextureAtlas map) {
            extraData = null;
            // AtlasSpriteVariants doesn't exist anywhere in this codebase (confirmed - only ever referenced,
            // never implemented; see PipeBaseModelGenStandard's class javadoc for the full explanation). Sprite
            // membership in the atlas is asset/JSON-driven now (RegisterSpriteSourcesEvent/atlases/*.json), not
            // runtime injection, so this just looks up whatever is already registered - falls back to the
            // atlas's own missing sprite (TextureAtlas#getSprite's documented behaviour) instead of synthesizing
            // a variant placeholder.
            sprite = map.getSprite(spriteLocation);
        }

        private TextureAtlasSprite getSpriteChecking() {
            if (sprite == null & !hasCalled) {
                hasCalled = true;
                String warnText = "[lib.sprite.holder] Tried to use the sprite " + spriteLocation + " before it was stitched!";
                if (DEBUG) {
                    BCLog.logger.warn(warnText, new Throwable());
                } else {
                    BCLog.logger.warn(warnText);
                }
            }
            return sprite;
        }

        public TextureAtlasSprite getSprite() {
            return getSpriteChecking();
        }

        @Override
        public double getInterpU(double u) {
            TextureAtlasSprite s = getSpriteChecking();
            return s == null ? u : s.getU0() + u * (s.getU1() - s.getU0());
        }

        @Override
        public double getInterpV(double v) {
            TextureAtlasSprite s = getSpriteChecking();
            return s == null ? v : s.getV0() + v * (s.getV1() - s.getV0());
        }

        @Override
        public void bindTexture() {
            // Intentionally empty - see ISprite's porting note.
        }

        @Override
        public Identifier getTextureLocation() {
            TextureAtlasSprite s = getSpriteChecking();
            return s == null ? TextureAtlas.LOCATION_BLOCKS : s.atlasLocation();
        }

        public DataMetadataSection getExtraData(boolean samePack) {
            if (extraData == null) {
                Identifier actualLocation = SpriteUtil.transformLocation(spriteLocation);
                extraData = MetadataLoader.getData(actualLocation, samePack);
            }
            if (extraData == null) {
                extraData = new DataMetadataSection(new JsonObject());
            }
            return extraData;
        }
    }
}
