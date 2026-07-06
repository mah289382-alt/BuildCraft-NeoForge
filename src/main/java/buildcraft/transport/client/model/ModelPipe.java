/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.model;

import java.util.ArrayList;
import java.util.List;

import com.google.common.collect.ImmutableList;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.transport.block.BlockPipeHolder;
import buildcraft.transport.client.model.PipeModelCacheAll.PipeAllCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheAll.PipeAllTranslucentKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.key.PipeModelKey;
import buildcraft.transport.tile.TilePipeHolder;

/** <b>Porting note:</b> {@code IBakedModel}/{@code ItemOverrideList}/{@code ItemCameraTransforms} are gone - the
 * real modern block-model interface is {@link BlockStateModel} (confirmed via its own decompiled source).
 * {@code getItemCameraTransforms}/{@code getOverrides} have no equivalent on it at all - those were always
 * item-rendering concerns ({@code ItemModel} territory now), irrelevant to a model that (per
 * {@code BCTransportModels}'s dropped {@code onModelBake} mapping) was only ever used as the block variant
 * ("pipe_holder#normal"), never the inventory icon - dropped entirely, nothing lost.
 * <p>
 * {@code getQuads(BlockState, Direction, long)} -&gt; {@code collectParts(BlockAndTintGetter, BlockPos,
 * BlockState, RandomSource, List)}, confirmed via the real {@code
 * net.neoforged.neoforge.client.extensions.BlockStateModelExtension} source (the world-aware override point
 * {@link BlockStateModel} actually exposes - its own base interface only has a deprecated no-context overload).
 * Its own javadoc explicitly says block-entity data must be fetched via {@code IBlockGetterExtension
 * #getModelData(BlockPos)} on the passed level - confirmed the real replacement for 1.12's {@code
 * IExtendedBlockState#getValue(BlockPipeHolder.PROP_TILE)} (itself already ported to {@code ModelData}/{@code
 * ModelProperty} on the {@code BlockPipeHolder}/{@code TilePipeHolder} side earlier this session). Unlike 1.12,
 * the property now stores the {@link TilePipeHolder} directly (not a {@code WeakReference}) since {@code
 * ModelData} is rebuilt fresh whenever the tile's data changes - no leak risk to guard against.
 * <p>
 * {@code MinecraftForgeClient.getRenderLayer()}/the old "ask which render layer is currently being baked for"
 * dance is gone, and isn't needed any more either - confirmed (same conclusion already reached for {@code
 * PluggableFacade}/{@code PlugBakerFacade} earlier this session) that translucency is now a per-quad property
 * ({@code BakedQuad}'s own baked material flags), not a per-call render-layer parameter. So instead of being
 * asked twice (once per layer) and returning a different quad list each time, this model now collects *all* of
 * its geometry - both the cutout pipe/plug quads and the translucent wire/stripe quads - into a single
 * {@link BlockStateModelPart}; the chunk renderer buckets the individual quads by their own material flags.
 * {@code Minecraft.getTextureMapBlocks().getMissingSprite()} -&gt; the missing sprite is now fetched from the
 * real block atlas via {@code Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)
 * .missingSprite()} (the same already-confirmed pattern used by the already-ported {@code SpriteHolderRegistry}),
 * wrapped in a {@link Material.Baked} record (the modern particle-icon return type, replacing the old direct
 * {@code TextureAtlasSprite} return). */
public enum ModelPipe implements BlockStateModel {
    INSTANCE;

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
        List<BlockStateModelPart> parts) {
        TilePipeHolder tile = level.getModelData(pos).get(BlockPipeHolder.PROP_TILE);

        List<BakedQuad> quads;
        if (tile == null || tile.getPipe() == null) {
            // Tile entity data not yet available, but BlockState connection properties are set
            // immediately by updateShape() (same tick the block is placed, like FenceBlock).
            // Use those to show connection arms until the tile entity syncs from the server.
            PipeModelKey key = PipeModelKey.fromBlockState(state);
            quads = PipeModelCacheBase.cacheCutout.bake(new PipeBaseCutoutKey(key));
        } else {
            List<BakedQuad> cutout = PipeModelCacheAll.cacheCutout.bake(new PipeAllCutoutKey(tile, state));
            List<BakedQuad> translucent = PipeModelCacheAll.cacheTranslucent.bake(new PipeAllTranslucentKey(tile));
            List<BakedQuad> combined = new ArrayList<>(cutout.size() + translucent.size());
            combined.addAll(cutout);
            combined.addAll(translucent);
            quads = combined;
        }

        parts.add(new Part(quads, particleMaterial()));
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
        // Deprecated, context-free overload - this model always needs the block entity, so there's nothing
        // useful to return here. Never called as long as the world-aware overload above is in use.
    }

    @Override
    public Material.Baked particleMaterial() {
        return new Material.Baked(
            Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).missingSprite(), false
        );
    }

    @Override
    public int materialFlags() {
        return 0;
    }

    private record Part(List<BakedQuad> quads, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(Direction direction) {
            return direction == null ? quads : ImmutableList.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public int materialFlags() {
            return 0;
        }
    }
}
