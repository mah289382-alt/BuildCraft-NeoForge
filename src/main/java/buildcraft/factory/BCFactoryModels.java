/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

import buildcraft.lib.client.model.ModelHolderVariable;

import buildcraft.factory.client.model.ModelHeatExchange;
import buildcraft.factory.client.render.RenderDistiller;
import buildcraft.factory.client.render.RenderHeatExchange;
import buildcraft.factory.client.render.RenderMiningWell;
import buildcraft.factory.client.render.RenderPump;
import buildcraft.factory.client.render.RenderTank;
import buildcraft.factory.tile.TileDistiller_BC8;

public class BCFactoryModels {
    public static final ModelHolderVariable DISTILLER = new ModelHolderVariable(
        "buildcraftfactory:bcmodels/tiles/distiller.json",
        TileDistiller_BC8.MODEL_FUNC_CTX
    );
    public static final ModelHolderVariable HEAT_EXCHANGE_STATIC = new ModelHolderVariable(
        "buildcraftfactory:bcmodels/tiles/heat_exchange_static.json",
        ModelHeatExchange.FUNCTION_CONTEXT
    );

    public static void register(IEventBus modBus) {
        modBus.addListener(BCFactoryModels::onRegisterRenderers);
        modBus.addListener(BCFactoryModels::onModelBake);
    }


    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BCFactoryBlocks.TILE_MINING_WELL.get(), ctx -> new RenderMiningWell());
        event.registerBlockEntityRenderer(BCFactoryBlocks.TILE_PUMP.get(), ctx -> new RenderPump());
        event.registerBlockEntityRenderer(BCFactoryBlocks.TILE_TANK.get(), ctx -> new RenderTank());
        event.registerBlockEntityRenderer(BCFactoryBlocks.TILE_DISTILLER.get(), ctx -> new RenderDistiller());
        event.registerBlockEntityRenderer(BCFactoryBlocks.TILE_HEAT_EXCHANGE.get(), ctx -> new RenderHeatExchange());
    }

    /** Porting note: 1.12 used {@code event.getModelRegistry().putObject(new ModelResourceLocation(
     * "buildcraftfactory:heat_exchange#normal"), new ModelHeatExchange())} plus a {@code StateMapperBase}/
     * {@code ModelLoader.setCustomStateMapper} redirecting every state to that one resource location. Neither
     * exists any more - the modern equivalent is injecting straight into this event's mutable {@code
     * bakingResult.blockStateModels()} map (a {@code Map<BlockState, BlockStateModel>}), once per real {@link
     * BlockState}, which is exactly what this does. No blockstate JSON is needed for this block: whatever
     * placeholder/missing model the loader already assigned each state gets overwritten here regardless. */

    @SubscribeEvent
    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        // Porting note: HEAT_EXCHANGE_STATIC's backing model JSON doesn't exist on disk yet
        // (assets/buildcraft/models/ doesn't exist at all in this project currently - a separate, not-yet-done
        // asset-authoring task), so ModelHeatExchange can't derive a particle texture from it -
        // ModelItemSimple's constructor throws in that case (a real bug for every other caller, but not here).
        // Skip overriding these block states entirely when that's the case, leaving whatever placeholder/missing
        // model the loader already assigned - rather than crashing the whole client over a missing optional
        // asset.
        if (!HEAT_EXCHANGE_STATIC.hasBakedQuads()) {
            return;
        }
        ModelHeatExchange model = new ModelHeatExchange();
        Map<BlockState, BlockStateModel> blockStateModels = event.getBakingResult().blockStateModels();
        for (BlockState state : BCFactoryBlocks.heatExchange.get().getStateDefinition().getPossibleStates()) {
            blockStateModels.put(state, model.toBlockStateModel(state));
        }
    }
}
