/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.client.model.plug;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;

import com.mojang.serialization.MapCodec;

import org.joml.Matrix4fc;
import org.joml.Vector3f;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;

import org.jspecify.annotations.Nullable;

import buildcraft.api.BCModules;

import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.misc.SpriteUtil;
import buildcraft.lib.misc.StackUtil;

import buildcraft.silicon.client.model.key.KeyPlugFacade;
import buildcraft.silicon.item.ItemPluggableFacade;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadePhasedState;
import buildcraft.silicon.plug.PluggableFacade;
import buildcraft.transport.BCTransportModels;
import buildcraft.transport.client.model.key.KeyPlugBlocker;

/** <b>Porting note:</b> mirrors {@code ModelGateItem}'s redesign exactly - see its class javadoc for the full
 * explanation of why 1.12's {@code IBakedModel}/{@code FacadeOverride extends ItemOverrideList} indirection
 * collapses away entirely under the modern {@link ItemModel#update}, which already receives the live
 * {@link ItemStack} directly. {@code BlockState#isFullBlock()} -&gt; the established
 * {@code Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))} replacement (same
 * pattern already used by {@code FacadeStateManager}). The {@code LoadingCache<KeyPlugFacade, IBakedModel>} is
 * now keyed to a {@link ModelItemSimple} (a real {@link ItemModel}) instead. Also added a minimal
 * {@link Unbaked} for the same reason/shape as {@code ModelGateItem}'s - ready for
 * {@code RegisterItemModelsEvent} wiring, not performed here (tracked under {@code task_33153922}). */
public final class ModelFacadeItem implements ItemModel {
    public static final ModelFacadeItem INSTANCE = new ModelFacadeItem();

    private static final LoadingCache<KeyPlugFacade, ModelItemSimple> cache = CacheBuilder.newBuilder()
        .expireAfterAccess(1, TimeUnit.MINUTES)
        .build(CacheLoader.from(key -> new ModelItemSimple(bakeForKey(key), ModelItemSimple.TRANSFORM_PLUG_AS_BLOCK, false)));

    private ModelFacadeItem() {
    }

    public static void onModelBake() {
        cache.invalidateAll();
    }

    private static List<BakedQuad> bakeForKey(KeyPlugFacade key) {
        List<BakedQuad> quads = new ArrayList<>();
        for (MutableQuad quad : PlugBakerFacade.INSTANCE.bakeForKey(key)) {
            quads.add(quad.toBakedItem());
        }

        boolean isFullBlock = Block.isShapeFullBlock(key.state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
        if (BCModules.TRANSPORT.isLoaded() && isFullBlock && !key.isHollow) {
            // Porting note: BCTransportModels#BLOCKER is private (a different package to this class) -
            // BAKER_PLUG_BLOCKER is the intended public access point, already returning fully-baked BakedQuads
            // (no MutableQuad#toBakedItem() conversion needed) rotated for the given side - Direction.WEST
            // matches the same convention this facade item model already uses for its own KeyPlugFacade above.
            quads.addAll(BCTransportModels.BAKER_PLUG_BLOCKER.bake(new KeyPlugBlocker(Direction.WEST)));
        }

        if (quads.isEmpty()) {
            // Porting note: PlugBakerFacade#bakeForKey can legitimately come back empty for some block states
            // (the exact cause wasn't pinned down further - state-model resolution in the vacuum
            // BlockAndTintGetter.EMPTY/BlockPos.ZERO context this baker uses can behave differently than a real
            // placed block), and ModelItemSimple's constructor deliberately rejects an empty quad list outright
            // (it needs at least one quad's sprite to derive a particle texture) - this crashed the moment this
            // item's icon needed to render at all (e.g. the creative-tab button icon, which previews
            // FacadeStateManager#previewState). A single flat missing-sprite quad is a strictly better fallback
            // than a crash; this should be rare enough in practice that visual accuracy here doesn't matter.
            MutableQuad fallback = ModelUtil.createFace(
                Direction.NORTH, new Vector3f(0.5f, 0.5f, 0.5f), new Vector3f(0.5f, 0.5f, 0.0f), new UvFaceData()
            );
            fallback.setSprite(SpriteUtil.missingSprite());
            fallback.texFromSprite(SpriteUtil.missingSprite());
            quads.add(fallback.toBakedItem());
        }
        return quads;
    }

    @Override
    public void update(
        ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
    ) {
        FacadeInstance inst = ItemPluggableFacade.getStates(StackUtil.asNonNull(item));
        FacadePhasedState state = inst.getCurrentStateForStack();
        // Porting note: was hardcoded to ChunkSectionLayer.TRANSLUCENT regardless of the previewed block -
        // PlugBakerFacade.bakeForKey filters its baked quads down to the requested layer, so an opaque block
        // (e.g. the default bricks preview, see FacadeStateManager#previewState) baked zero quads on the wrong
        // layer, and ModelItemSimple's constructor rejects an empty quad list outright ("no particle texture to
        // derive"), crashing the moment this item's icon needed to render (e.g. the creative-tab button icon).
        // PluggableFacade#isTranslucent (now public for this) is the same check the in-world renderer already
        // uses to pick between CUTOUT and TRANSLUCENT per block.
        ChunkSectionLayer layer = PluggableFacade.isTranslucent(state.stateInfo.state)
            ? ChunkSectionLayer.TRANSLUCENT
            : ChunkSectionLayer.CUTOUT;
        KeyPlugFacade key = new KeyPlugFacade(layer, Direction.WEST, state.stateInfo.state, inst.isHollow);
        cache.getUnchecked(key).update(output, item, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // No JSON-loaded model dependency - geometry is baked entirely in Java from the live facade state.
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return INSTANCE;
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
