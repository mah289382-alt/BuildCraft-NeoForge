/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import java.util.List;
import java.util.Map;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;

import buildcraft.api.transport.pipe.PipeApiClient;
import buildcraft.api.transport.pluggable.IPluggableStaticBaker;

import buildcraft.lib.client.model.ModelHolderVariable;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.model.plug.PlugBakerSimple;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.node.value.NodeVariableObject;

import buildcraft.transport.client.PipeBlockColours;
import buildcraft.transport.client.model.ModelPipe;
import buildcraft.transport.client.model.ModelPipeItem;
import buildcraft.transport.client.model.key.KeyPlugBlocker;
import buildcraft.transport.client.model.key.KeyPlugPowerAdaptor;
import buildcraft.transport.client.render.PipeBehaviourRendererStripes;
import buildcraft.transport.client.render.PipeFlowRendererFluids;
import buildcraft.transport.client.render.PipeFlowRendererItems;
import buildcraft.transport.client.render.PipeFlowRendererPower;
import buildcraft.transport.client.render.PipeFlowRendererRf;
import buildcraft.transport.client.render.RenderPipeHolder;
import buildcraft.transport.pipe.behaviour.PipeBehaviourStripes;
import buildcraft.transport.pipe.flow.PipeFlowFluids;
import buildcraft.transport.pipe.flow.PipeFlowItems;
import buildcraft.transport.pipe.flow.PipeFlowPower;
import buildcraft.transport.pipe.flow.PipeFlowRedstoneFlux;

/** <b>Porting note:</b> mirrors the already-ported {@code BCSiliconModels}/{@code BCEnergyModels} split. The
 * per-plug "live preview" quad generation below ({@code getStripesDynQuads}, consumed by the pipe-plug bakers
 * registered in {@link #fmlInit}) was already valid modern code and is unchanged, just with the deprecated
 * {@code ModelHolderStatic} ("unused, duplicated code with ModelHolderVariable") replaced by
 * {@link ModelHolderVariable} fed a trivial {@link FunctionContext} for the 2 models that never had any
 * tickable variables ({@code BLOCKER}/{@code POWER_ADAPTER}).
 * <p>
 * {@code RenderUtil.registerBlockColour}/{@code IBlockColor} - unlike the item-tint system ({@code
 * ItemTintSource}, confirmed data-driven/{@code MapCodec}-based in {@code FacadeItemColours}'s own porting
 * note), block tinting is still a plain runtime registration: confirmed via the real decompiled {@code
 * BlockColors}/{@code RegisterColorHandlersEvent} sources that {@code BlockColors.register(List<
 * BlockTintSource>, Block...)} (fired during {@code RegisterColorHandlersEvent.BlockTintSources}) takes already
 * -constructed Java objects directly, no codec/JSON involved - so {@code PipeBlockColours} could be (and was)
 * fully ported to the real {@link net.minecraft.client.color.block.BlockTintSource} interface and wired up here
 * for real, unlike the item-icon system below.
 * <p>
 * {@code ClientRegistry.bindTileEntitySpecialRenderer} for {@link RenderPipeHolder} -&gt; {@code
 * EntityRenderersEvent.RegisterRenderers#registerBlockEntityRenderer}, matching {@code BCSiliconModels}'s own
 * registration of {@code RenderLaser}. {@code RenderPipeHolder} itself, plus the entire {@code
 * IPlugDynamicRenderer}/{@code IPipeFlowRenderer}/{@code IPipeBehaviourRenderer} cluster it dispatches to (every
 * flow/behaviour/plug renderer), has since been fully ported off {@code BufferBuilder} onto {@code
 * MultiBufferSource} - see {@link RenderPipeHolder}'s own class javadoc for the full explanation.
 * <p>
 * <b>Still dropped, tracked as a follow-up task:</b> the entire custom item-icon baking system ({@code
 * ModelBakeEvent}/{@code IBakedModel}/{@code ModelPipe}/{@code ModelPipeItem}/{@code ModelPluggableItem}-as
 * -inventory-icon for the blocker/power-adaptor plugs) - the exact same gap already deferred for {@code
 * BCSiliconModels} (see its class javadoc and {@code task_33153922}); the modern replacement needs {@code
 * ItemModel}/{@code RegisterItemModelsEvent}, real per-file work not guessed at here. */
public class BCTransportModels {
    private static final ModelHolderVariable BLOCKER;
    private static final ModelHolderVariable POWER_ADAPTER;

    private static final ModelHolderVariable STRIPES;
    private static final NodeVariableObject<Direction> STRIPES_DIRECTION;

    public static final IPluggableStaticBaker<KeyPlugBlocker> BAKER_PLUG_BLOCKER;
    public static final IPluggableStaticBaker<KeyPlugPowerAdaptor> BAKER_PLUG_POWER_ADAPTOR;

    static {
        BLOCKER = getStaticModel("plugs/blocker");
        POWER_ADAPTER = getStaticModel("plugs/power_adapter");

        BAKER_PLUG_BLOCKER = new PlugBakerSimple<>(BLOCKER::getCutoutQuads);
        BAKER_PLUG_POWER_ADAPTOR = new PlugBakerSimple<>(POWER_ADAPTER::getCutoutQuads);

        FunctionContext fnCtx = DefaultContexts.createWithAll();
        STRIPES_DIRECTION = fnCtx.putVariableObject("side", Direction.class);
        STRIPES = getModel("pipes/stripes", fnCtx);
    }

    /** No tickable variables - just a trivial context to satisfy {@link ModelHolderVariable}'s constructor,
     * replacing the deprecated {@code ModelHolderStatic}. */
    private static ModelHolderVariable getStaticModel(String str) {
        return new ModelHolderVariable("buildcrafttransport:bcmodels/" + str + ".json", DefaultContexts.createWithAll());
    }

    private static ModelHolderVariable getModel(String str, FunctionContext fnCtx) {
        return new ModelHolderVariable("buildcrafttransport:bcmodels/" + str + ".json", fnCtx);
    }

    /** Wire up this module's block-tint registration to the mod event bus - call once from {@code BCTransport}'s
     * constructor. */
    public static void register(IEventBus modBus) {
        modBus.addListener(BCTransportModels::onRegisterBlockColours);
        modBus.addListener(BCTransportModels::onRegisterRenderers);
        modBus.addListener(BCTransportModels::onRegisterItemModels);
        modBus.addListener(BCTransportModels::onModelBake);
        modBus.addListener(BCTransportModels::onModifyBakingResult);
    }

    /** Porting note: {@link ModelPipe} (the real per-tile pipe-body {@code BlockStateModel}, dispatching on
     * {@code ModelData}/{@code PROP_TILE} - already fully implemented, see its own class javadoc) was never
     * actually wired up to the "buildcraft:pipe_holder" block at all - confirmed by it having zero references
     * anywhere else in the codebase. Without this, every pipe state fell back to whatever placeholder/missing
     * model the loader assigned from the blockstate JSON, rendering nothing (only the BlockEntityRenderer's
     * wires/pluggables/flow-contents would show, which are legitimately empty for a bare unconnected pipe -
     * exactly the "invisible block, casts a shadow" symptom). Matches {@code BCFactoryModels#onModelBake}'s own
     * identical pattern for {@code ModelHeatExchange} - overwrite every real {@link BlockState} of this block in
     * the mutable {@code blockStateModels()} map, no blockstate JSON needed. */
    private static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> blockStateModels = event.getBakingResult().blockStateModels();
        for (BlockState state : BCTransportBlocks.pipeHolder.get().getStateDefinition().getPossibleStates()) {
            blockStateModels.put(state, ModelPipe.INSTANCE);
        }
    }

    /** Porting note: {@link ModelPipeItem} was already fully ported as a real {@code ItemModel} (handles every
     * pipe material/colour generically via the live {@code IItemPipe}/{@code PipeDefinition} - see its own class
     * javadoc), but its {@code Unbaked} {@code MapCodec} was never registered under an {@link Identifier}, so no
     * {@code items/pipe_*.json} could ever reference it. Registered once here under {@code buildcraft:pipe} -
     * every pipe item's {@code items/*.json} points at this same single type, matching how {@link ModelPipeItem}
     * itself dispatches on {@code item.getItem()} rather than needing a separate registration per material. */
    private static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "pipe"), ModelPipeItem.Unbaked.MAP_CODEC);
    }

    /** Porting note: matches {@code BCSiliconModels#onModelBake}'s own porting note - {@link ModelPipeItem}
     * caches baked {@code ModelItemSimple}s keyed by sprite-bearing state, which must be dropped on every
     * resource reload. */
    private static void onModelBake(ModelEvent.BakingCompleted event) {
        ModelPipeItem.onModelBake();
    }

    private static void onRegisterBlockColours(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(PipeBlockColours.INSTANCE), BCTransportBlocks.pipeHolder.get());
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BCTransportBlocks.TILE_PIPE_HOLDER.get(), ctx -> new RenderPipeHolder());
    }

    public static void fmlInit() {
        PipeApiClient.registry.registerBaker(KeyPlugBlocker.class, BAKER_PLUG_BLOCKER);
        PipeApiClient.registry.registerBaker(KeyPlugPowerAdaptor.class, BAKER_PLUG_POWER_ADAPTOR);

        PipeApiClient.registry.registerRenderer(PipeFlowItems.class, PipeFlowRendererItems.INSTANCE);
        PipeApiClient.registry.registerRenderer(PipeFlowFluids.class, PipeFlowRendererFluids.INSTANCE);
        PipeApiClient.registry.registerRenderer(PipeFlowPower.class, PipeFlowRendererPower.INSTANCE);
        PipeApiClient.registry.registerRenderer(PipeFlowRedstoneFlux.class, PipeFlowRendererRf.INSTANCE);

        PipeApiClient.registry.registerRenderer(PipeBehaviourStripes.class, PipeBehaviourRendererStripes.INSTANCE);
    }

    public static void fmlPostInit() {
    }

    public static MutableQuad[] getStripesDynQuads(Direction side) {
        STRIPES_DIRECTION.value = side;
        return STRIPES.getCutoutQuads();
    }
}
