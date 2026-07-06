/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

import org.jspecify.annotations.Nullable;

/** Render-state for the 3D blueprint/schematic preview shown in {@code GuiReplacer}/{@code GuiElectronicLibrary}.
 * <p>
 * <b>Porting note:</b> this is BuildCraft's own custom "picture-in-picture" content type, following the exact same
 * pattern vanilla uses for {@code GuiEntityRenderState}/{@code GuiSignRenderState}/{@code GuiBookModelRenderState}
 * (see those classes and {@code PictureInPictureRenderer}). 1.21's deferred GUI renderer has no generic "draw
 * arbitrary 3D content" primitive - new content types must be a {@link PictureInPictureRenderState} consumed by a
 * matching {@link net.minecraft.client.gui.render.pip.PictureInPictureRenderer}, registered via NeoForge's
 * {@code RegisterPictureInPictureRenderersEvent} (see {@link GuiSnapshotRenderer}, registered in
 * {@code buildcraft.builders.BCBuildersModels}). */
public record GuiSnapshotRenderState(
    Snapshot snapshot, FakeWorld world, int x0, int y0, int x1, int y1,
    @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {
    public GuiSnapshotRenderState(Snapshot snapshot, FakeWorld world, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea) {
        this(snapshot, world, x0, y0, x1, y1, scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
    }

    @Override
    public float scale() {
        return 1.0F;
    }
}
