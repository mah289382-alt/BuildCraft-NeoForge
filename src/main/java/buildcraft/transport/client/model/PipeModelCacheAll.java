/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.transport.block.BlockPipeHolder;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import buildcraft.lib.client.model.IModelCache;
import buildcraft.lib.client.model.ModelCacheJoiner;
import buildcraft.lib.client.model.ModelCacheJoiner.ModelKeyWrapper;

import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseTranslucentKey;
import buildcraft.transport.client.model.PipeModelCachePluggable.PluggableKey;
import buildcraft.transport.tile.TilePipeHolder;

public class PipeModelCacheAll {
    static final IModelCache<PipeAllCutoutKey> cacheCutout;
    static final IModelCache<PipeAllTranslucentKey> cacheTranslucent;

    static {
        List<ModelKeyWrapper<PipeAllCutoutKey, ?>> cutout = new ArrayList<>();
        cutout.add(new ModelKeyWrapper<>(PipeAllCutoutKey::getBaseCutout, PipeModelCacheBase.cacheCutout));
        cutout.add(new ModelKeyWrapper<>(PipeAllCutoutKey::getPluggable, PipeModelCachePluggable.cacheCutoutAll));
        cacheCutout = new ModelCacheJoiner<>(cutout);

        List<ModelKeyWrapper<PipeAllTranslucentKey, ?>> translucent = new ArrayList<>();
        translucent.add(new ModelKeyWrapper<>(PipeAllTranslucentKey::getBaseTranslucent, PipeModelCacheBase.cacheTranslucent));
        translucent.add(new ModelKeyWrapper<>(PipeAllTranslucentKey::getPluggable, PipeModelCachePluggable.cacheTranslucentAll));
        cacheTranslucent = new ModelCacheJoiner<>(translucent);
    }

    public static List<BakedQuad> getCutoutModel(TilePipeHolder tile) {
        return cacheCutout.bake(new PipeAllCutoutKey(tile, tile.getBlockState()));
    }

    public static List<BakedQuad> getTranslucentModel(TilePipeHolder tile) {
        return cacheTranslucent.bake(new PipeAllTranslucentKey(tile));
    }

    public static void clearModels() {
        cacheCutout.clear();
        cacheTranslucent.clear();
    }

    /** Builds a PipeModelKey from the tile, supplementing any zero-distance faces with the BlockState
     *  connection properties. This bridges the gap between "BlockState updated by updateShape" and
     *  "tile entity synced by ClientboundBlockEntityDataPacket", giving fence-like instant updates. */
    private static buildcraft.transport.client.model.key.PipeModelKey buildKey(TilePipeHolder tile, BlockState state) {
        buildcraft.transport.client.model.key.PipeModelKey tileKey = tile.getPipe().getModel();
        float[] mc = tileKey.connected.clone();
        for (Direction face : Direction.values()) {
            int i = face.ordinal();
            if (mc[i] == 0 && state.getValue(BlockPipeHolder.CONNECTED_BY_DIR.get(face))) {
                mc[i] = 0.25f;
            }
        }
        return new buildcraft.transport.client.model.key.PipeModelKey(
            tileKey.definition, tileKey.center, tileKey.sides, mc, tileKey.colour);
    }

    public static class PipeAllCutoutKey {
        private final PipeBaseCutoutKey cutout;
        private final PluggableKey pluggable;
        private final int hash;

        public PipeAllCutoutKey(TilePipeHolder tile, BlockState state) {
            cutout = new PipeBaseCutoutKey(buildKey(tile, state));
            this.pluggable = new PluggableKey(ChunkSectionLayer.CUTOUT, tile);
            hash = Objects.hash(cutout, pluggable);
        }

        public PipeBaseCutoutKey getBaseCutout() {
            return cutout;
        }

        public PluggableKey getPluggable() {
            return pluggable;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null) return false;
            if (getClass() != obj.getClass()) return false;
            PipeAllCutoutKey other = (PipeAllCutoutKey) obj;
            return cutout.equals(other.cutout) && pluggable.equals(other.pluggable);
        }

        @Override
        public String toString() {
            return "PipeAllCutoutKey [base=" + cutout + ", pluggable = " + pluggable + "]";
        }
    }

    public static class PipeAllTranslucentKey {
        private final PipeBaseTranslucentKey translucent;
        private final PluggableKey pluggable;
        private final int hash;

        public PipeAllTranslucentKey(TilePipeHolder tile) {
            translucent = new PipeBaseTranslucentKey(tile.getPipe().getModel());
            this.pluggable = new PluggableKey(ChunkSectionLayer.TRANSLUCENT, tile);
            hash = Objects.hash(translucent, pluggable);
        }

        public PipeBaseTranslucentKey getBaseTranslucent() {
            return translucent;
        }

        public PluggableKey getPluggable() {
            return pluggable;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null) return false;
            if (getClass() != obj.getClass()) return false;
            PipeAllTranslucentKey other = (PipeAllTranslucentKey) obj;
            return translucent.equals(other.translucent) && pluggable.equals(other.pluggable);
        }

        @Override
        public String toString() {
            return "PipeAllTranslucentKey [base=" + translucent + ", pluggable = " + pluggable + "]";
        }
    }
}
