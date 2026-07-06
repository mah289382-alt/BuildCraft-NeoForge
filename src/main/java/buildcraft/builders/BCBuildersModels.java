/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

import buildcraft.builders.client.render.RenderArchitectTable;
import buildcraft.builders.client.render.RenderBuilder;
import buildcraft.builders.client.render.RenderFiller;
import buildcraft.builders.client.render.RenderQuarry;
import buildcraft.builders.snapshot.GuiSnapshotRenderState;
import buildcraft.builders.snapshot.GuiSnapshotRenderer;

/** Mirrors the {@code BCCoreModels}/{@code BCFactoryModels} pattern: registers this module's block entity renderers
 * on the mod event bus via {@link EntityRenderersEvent.RegisterRenderers}, since
 * {@code BlockEntityRenderers.register()} is private in 1.21 and cannot be called directly. Also registers
 * {@link GuiSnapshotRenderer}, BuildCraft's custom picture-in-picture renderer for the blueprint/schematic 3D
 * preview, via NeoForge's {@link RegisterPictureInPictureRenderersEvent}. */
public class BCBuildersModels {
    public static void register(IEventBus modBus) {
        modBus.addListener(BCBuildersModels::onRegisterRenderers);
        modBus.addListener(BCBuildersModels::onRegisterPictureInPictureRenderers);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BCBuildersBlocks.TILE_ARCHITECT.get(), ctx -> new RenderArchitectTable());
        event.registerBlockEntityRenderer(BCBuildersBlocks.TILE_BUILDER.get(), ctx -> new RenderBuilder());
        event.registerBlockEntityRenderer(BCBuildersBlocks.TILE_FILLER.get(), ctx -> new RenderFiller());
        event.registerBlockEntityRenderer(BCBuildersBlocks.TILE_QUARRY.get(), ctx -> new RenderQuarry());
    }

    private static void onRegisterPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(GuiSnapshotRenderState.class, GuiSnapshotRenderer::new);
    }
}
