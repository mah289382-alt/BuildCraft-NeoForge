/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;

import buildcraft.api.enums.EnumPowerStage;

import buildcraft.lib.client.model.ModelHolderVariable;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.engine.TileEngineBase_BC8;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.node.value.NodeVariableDouble;
import buildcraft.lib.expression.node.value.NodeVariableObject;
import buildcraft.lib.misc.ExpressionCompat;
import buildcraft.lib.misc.data.ModelVariableData;

import buildcraft.energy.client.model.ModelMjDynamoItem;
import buildcraft.energy.client.render.RenderDynamoMJ;
import buildcraft.energy.client.render.RenderEngineIron;
import buildcraft.energy.client.render.RenderEngineRF;
import buildcraft.energy.client.render.RenderEngineStone;
import buildcraft.energy.tile.TileDynamoMJ;
import buildcraft.energy.tile.TileEngineIron_BC8;
import buildcraft.energy.tile.TileEngineRF;
import buildcraft.energy.tile.TileEngineStone_BC8;

/** <b>Porting note:</b> the per-tile "live preview" quad generation below ({@code getStoneEngineQuads}/etc,
 * consumed by the already-ported {@code RenderEngineStone}/etc {@code BlockEntityRenderer}s) was already valid
 * modern code and is unchanged. What's been removed:
 * <ul>
 *   <li>{@code onModelRegistry(ModelRegistryEvent)} (custom fluid state-mapper registration) - not needed at
 *       all any more; fluid block model variants are handled by the blockstate JSON's fluid_type tag.</li>
 *   <li>The fluid-model half of the old {@code onModelBake(ModelBakeEvent)} - now handled centrally for every
 *       BuildCraft fluid by {@code FluidManager#onRegisterFluidModels} (a {@code RegisterFluidModelsEvent}
 *       subscriber), not per-module.</li>
 *   <li>The item-model half of {@code onModelBake} (custom baked models for the 4 engine/dynamo items, showing
 *       a live animated preview in the inventory icon instead of a static JSON model) - this needs the modern
 *       {@code ModelEvent.ModifyBakingResult} event plus a real {@code ItemModel} implementation, and {@code
 *       ModelItemSimple} (the helper class this used) turned out to be its own large, entirely-unported file
 *       (1.12 {@code IBakedModel}/{@code ItemCameraTransforms}/{@code org.lwjgl.util.vector.Vector3f}, none of
 *       which exist in this MC version - the modern equivalent is {@code ItemDisplayContext}-based). No {@code
 *       assets/buildcraftenergy/models/item/*.json} fallback models exist on disk either, so these 4 items
 *       currently have no model at all (missing-texture icon) regardless - flagged as its own task rather than
 *       guessed at here, since it needs real visual verification once done.</li>
 * </ul> */
public class BCEnergyModels {
    /** Wire up this module's {@link net.minecraft.client.renderer.blockentity.BlockEntityRenderer} registrations
     * to the mod event bus - call once from {@code BCEnergy}'s constructor, alongside {@code BCEnergyBlocks
     * .preInit()} (matching the {@code BCCoreModels}/{@code BCFactoryModels} pattern). */
    public static void register(IEventBus modBus) {
        modBus.addListener(BCEnergyModels::onRegisterRenderers);
        modBus.addListener(BCEnergyModels::onRegisterItemModels);
        modBus.addListener(BCEnergyModels::onModelBake);
    }


    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (BCEnergyBlocks.TILE_ENGINE_STONE.isBound())
            event.registerBlockEntityRenderer(BCEnergyBlocks.TILE_ENGINE_STONE.get(), ctx -> RenderEngineStone.INSTANCE);
        if (BCEnergyBlocks.TILE_ENGINE_IRON.isBound())
            event.registerBlockEntityRenderer(BCEnergyBlocks.TILE_ENGINE_IRON.get(), ctx -> RenderEngineIron.INSTANCE);
        if (BCEnergyBlocks.TILE_ENGINE_RF.isBound())
            event.registerBlockEntityRenderer(BCEnergyBlocks.TILE_ENGINE_RF.get(), ctx -> RenderEngineRF.INSTANCE);
        // TILE_MJ_DYNAMO is only populated if BCEnergyConfig.enableMjDynamo is set (see BCEnergyBlocks.preInit).
        if (BCEnergyBlocks.TILE_MJ_DYNAMO != null) {
            event.registerBlockEntityRenderer(BCEnergyBlocks.TILE_MJ_DYNAMO.get(), ctx -> RenderDynamoMJ.INSTANCE);
        }
    }

    /** Porting note: wires up {@link ModelMjDynamoItem} - see {@code ModelEngineItem}'s class javadoc (registered
     * by {@code BCCoreModels}) for the full reasoning; the MJ dynamo item needs the identical fix since it's a
     * standalone item rather than an {@code EnumEngineType} variant. */

    private static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "mj_dynamo"), ModelMjDynamoItem.Unbaked.MAP_CODEC);
    }


    private static void onModelBake(ModelEvent.BakingCompleted event) {
        ModelMjDynamoItem.onModelBake();
    }

    private static final NodeVariableDouble ENGINE_PROGRESS;
    private static final NodeVariableObject<EnumPowerStage> ENGINE_STAGE;
    private static final NodeVariableObject<Direction> ENGINE_FACING;

    private static final ModelHolderVariable ENGINE_STONE;
    private static final ModelHolderVariable ENGINE_IRON;
    private static final ModelHolderVariable ENGINE_RF;
    private static final ModelHolderVariable MJ_DYNAMO;

    static {
        FunctionContext fnCtx = new FunctionContext(ExpressionCompat.ENUM_POWER_STAGE, DefaultContexts.createWithAll());
        ENGINE_PROGRESS = fnCtx.putVariableDouble("progress");
        ENGINE_STAGE = fnCtx.putVariableObject("stage", EnumPowerStage.class);
        ENGINE_FACING = fnCtx.putVariableObject("direction", Direction.class);
        ENGINE_STONE = new ModelHolderVariable(
            "buildcraftenergy:bcmodels/block/engine_stone.json",
            fnCtx
        );
        ENGINE_IRON = new ModelHolderVariable(
            "buildcraftenergy:bcmodels/block/engine_iron.json",
            fnCtx
        );
        ENGINE_RF = new ModelHolderVariable(
            "buildcraftenergy:bcmodels/block/engine_rf.json",
            fnCtx
        );
        MJ_DYNAMO = new ModelHolderVariable(
            "buildcraftenergy:bcmodels/block/mj_dynamo.json",
            fnCtx
        );
    }

    private static MutableQuad[] getEngineQuads(ModelHolderVariable model,
                                                TileEngineBase_BC8 tile,
                                                float partialTicks) {
        ENGINE_PROGRESS.value = tile.getProgressClient(partialTicks);
        ENGINE_STAGE.value = tile.getPowerStage();
        ENGINE_FACING.value = tile.getCurrentFacing();
        if (tile.clientModelData.hasNoNodes()) {
            tile.clientModelData.setNodes(model.createTickableNodes());
        }
        tile.clientModelData.refresh();
        return model.getCutoutQuads();
    }

    public static MutableQuad[] getStoneEngineQuads(TileEngineStone_BC8 tile, float partialTicks) {
        return getEngineQuads(ENGINE_STONE, tile, partialTicks);
    }

    public static MutableQuad[] getIronEngineQuads(TileEngineIron_BC8 tile, float partialTicks) {
        return getEngineQuads(ENGINE_IRON, tile, partialTicks);
    }

    public static MutableQuad[] getRfEngineQuads(TileEngineRF tile, float partialTicks) {
        return getEngineQuads(ENGINE_RF, tile, partialTicks);
    }

    public static MutableQuad[] getMjDynamoQuads(TileDynamoMJ tile, float partialTicks) {
        ENGINE_PROGRESS.value = tile.getProgressClient(partialTicks);
        ENGINE_STAGE.value = tile.getPowerStage();
        ENGINE_FACING.value = tile.getCurrentDirection();
        if (tile.clientModelData.hasNoNodes()) {
            tile.clientModelData.setNodes(MJ_DYNAMO.createTickableNodes());
        }
        tile.clientModelData.refresh();
        return MJ_DYNAMO.getCutoutQuads();
    }

    /** Porting note: matches the original 1.12 {@code onModelBake(ModelBakeEvent)}'s item-icon injection -
     * progress=0.2/stage=BLUE/facing=UP is the same fixed "static preview" pose the original baked once into
     * the model registry. There's no live tile for an item icon, so a private {@link ModelVariableData} (not
     * tied to any tile) stands in for {@code tile.clientModelData}. */
    private static final ModelVariableData ITEM_VAR_DATA = new ModelVariableData();

    private static MutableQuad[] getEngineItemQuads(ModelHolderVariable model, EnumPowerStage stage) {
        ENGINE_PROGRESS.value = 0.2;
        ENGINE_STAGE.value = stage;
        ENGINE_FACING.value = Direction.UP;
        ITEM_VAR_DATA.setNodes(model.createTickableNodes());
        ITEM_VAR_DATA.tick();
        ITEM_VAR_DATA.refresh();
        return model.getCutoutQuads();
    }

    public static MutableQuad[] getStoneEngineItemQuads() {
        return getEngineItemQuads(ENGINE_STONE, EnumPowerStage.BLUE);
    }

    public static MutableQuad[] getIronEngineItemQuads() {
        return getEngineItemQuads(ENGINE_IRON, EnumPowerStage.BLUE);
    }

    public static MutableQuad[] getRfEngineItemQuads() {
        return getEngineItemQuads(ENGINE_RF, EnumPowerStage.BLUE);
    }

    public static MutableQuad[] getMjDynamoItemQuads() {
        return getEngineItemQuads(MJ_DYNAMO, EnumPowerStage.BLUE);
    }
}
