/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core;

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

import buildcraft.core.client.model.ModelEngineItem;
import buildcraft.core.client.render.RenderEngineCreative;
import buildcraft.core.client.render.RenderEngineWood;
import buildcraft.core.client.render.RenderMarkerVolume;
import buildcraft.core.tile.TileEngineCreative;
import buildcraft.core.tile.TileEngineRedstone_BC8;

public class BCCoreModels {
    private static final NodeVariableDouble ENGINE_PROGRESS;
    private static final NodeVariableObject<EnumPowerStage> ENGINE_STAGE;
    private static final NodeVariableObject<Direction> ENGINE_FACING;

    private static final ModelHolderVariable ENGINE_REDSTONE;
    private static final ModelHolderVariable ENGINE_CREATIVE;

    static {
        // Porting note: the original passed ExpressionCompat.ENUM_POWER_STAGE as an extra parent alongside
        // DefaultContexts.createWithAll() - dropped here during the port, which left every "stage == overheat"
        // style expression in engine_base.json/engine_creative.json/engine_redstone.json unable to resolve the
        // EnumPowerStage constants at all ("Unknown variable 'overheat'"). Restored to match the original.
        FunctionContext fnCtx = new FunctionContext("engine", DefaultContexts.createWithAll(),
            ExpressionCompat.ENUM_POWER_STAGE);
        ENGINE_PROGRESS = fnCtx.putVariableDouble("progress");
        ENGINE_STAGE = fnCtx.putVariableObject("stage", EnumPowerStage.class);
        ENGINE_FACING = fnCtx.putVariableObject("direction", Direction.class);

        ENGINE_REDSTONE = new ModelHolderVariable(
            "buildcraftcore:bcmodels/block/engine_redstone.json",
            fnCtx
        );
        ENGINE_CREATIVE = new ModelHolderVariable(
            "buildcraftcore:bcmodels/block/engine_creative.json",
            fnCtx
        );
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(BCCoreModels::onRegisterRenderers);
        modBus.addListener(BCCoreModels::onRegisterItemModels);
        modBus.addListener(BCCoreModels::onModelBake);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BCCoreBlocks.TILE_MARKER_VOLUME.get(), ctx -> new RenderMarkerVolume());
        event.registerBlockEntityRenderer(BCCoreBlocks.TILE_ENGINE_WOOD.get(), ctx -> RenderEngineWood.INSTANCE);
        event.registerBlockEntityRenderer(BCCoreBlocks.TILE_ENGINE_CREATIVE.get(), ctx -> RenderEngineCreative.INSTANCE);
    }

    /** Porting note: wires up {@link ModelEngineItem} (see its class javadoc - replaces 1.12's
     * {@code onModelBake(ModelBakeEvent)} item-icon injection, which crashed vanilla's model parser once
     * ported as-is since the expression-driven {@code engine_base.json} format has no modern equivalent without
     * this explicit {@code "loader"}-style registration). */

    private static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "engine"), ModelEngineItem.Unbaked.MAP_CODEC);
    }

    /** Porting note: see {@code BCSiliconModels#onModelBake}'s identical reasoning - the cached
     * {@code ModelItemSimple} per engine type holds live sprites that go stale on every resource reload. */

    private static void onModelBake(ModelEvent.BakingCompleted event) {
        ModelEngineItem.onModelBake();
    }

    // Porting note: 1.12's Item.getFontRenderer(ItemStack) hook (the paintbrush used it, via
    // SpecialColourFontRenderer, to show its dye colour as inline-coloured tooltip text) has no modern
    // equivalent at all and is dropped - same conclusion already reached for ItemPluggableLens/ItemWire/
    // ItemPipeHolder's own identical hook. Font's rendering provider is a private field with no way to read it
    // back out of an existing Font, so "subclass Font to inject custom per-segment colours" isn't possible any
    // more - see SpecialColourFontRenderer's deletion. This was the last real registration of it
    // (IClientItemExtensions#getFont, registered here rather than overridden directly on the Item subclass),
    // so it's now fully orphaned and removed.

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

    public static MutableQuad[] getRedstoneEngineQuads(TileEngineRedstone_BC8 tile, float partialTicks) {
        return getEngineQuads(ENGINE_REDSTONE, tile, partialTicks);
    }

    public static MutableQuad[] getCreativeEngineQuads(TileEngineCreative tile, float partialTicks) {
        return getEngineQuads(ENGINE_CREATIVE, tile, partialTicks);
    }

    /** Porting note: matches the original 1.12 {@code onModelBake(ModelBakeEvent)}'s item-icon injection -
     * progress=0.2/facing=UP for both, stage=BLUE for wood and stage=BLACK for creative, the same fixed "static
     * preview" pose the original baked once into the model registry. There's no live tile for an item icon, so a
     * private {@link ModelVariableData} (not tied to any tile) stands in for {@code tile.clientModelData}. */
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

    public static MutableQuad[] getWoodEngineItemQuads() {
        return getEngineItemQuads(ENGINE_REDSTONE, EnumPowerStage.BLUE);
    }

    public static MutableQuad[] getCreativeEngineItemQuads() {
        return getEngineItemQuads(ENGINE_CREATIVE, EnumPowerStage.BLACK);
    }
}
