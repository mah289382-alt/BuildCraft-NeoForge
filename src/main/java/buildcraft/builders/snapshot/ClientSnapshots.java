/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;


import buildcraft.lib.net.MessageManager;

/** <b>Porting note:</b> {@code renderSnapshot} used to manually push GL viewport/scissor/projection state and draw
 * the blueprint preview with immediate-mode GL11/BufferBuilder calls - 1.21 has no such global GL state to push, so
 * 3D content inside a 2D GUI is rendered via a dedicated render-to-texture extension point instead. See {@link
 * GuiSnapshotRenderState}/{@link GuiSnapshotRenderer} for the actual rendering logic; this class now just builds
 * the {@link FakeWorld} and submits the render-state for the GUI renderer to pick up. */
public enum ClientSnapshots {
    INSTANCE;

    private final List<Snapshot> snapshots = new ArrayList<>();
    private final List<Snapshot.Key> pending = new ArrayList<>();
    private final Map<Snapshot.Key, FakeWorld> worlds = new HashMap<>();

    public Snapshot getSnapshot(Snapshot.Key key) {
        Snapshot found = snapshots.stream().filter(snapshot -> snapshot.key.equals(key)).findFirst().orElse(null);
        if (found == null && !pending.contains(key)) {
            pending.add(key);
            MessageManager.sendToServer(new MessageSnapshotRequest(key));
        }
        return found;
    }

    public void onSnapshotReceived(Snapshot snapshot) {
        pending.remove(snapshot.key);
        snapshots.add(snapshot);
    }


    public void renderSnapshot(GuiGraphicsExtractor graphics, Snapshot.Header header, int offsetX, int offsetY, int sizeX, int sizeY) {
        if (header == null) {
            return;
        }
        Snapshot snapshot = getSnapshot(header.key);
        if (snapshot == null) {
            return;
        }
        renderSnapshot(graphics, snapshot, offsetX, offsetY, sizeX, sizeY);
    }


    public void renderSnapshot(GuiGraphicsExtractor graphics, Snapshot snapshot, int offsetX, int offsetY, int sizeX, int sizeY) {
        FakeWorld world = worlds.computeIfAbsent(snapshot.key, key -> {
            FakeWorld localWorld = new FakeWorld();
            localWorld.uploadSnapshot(snapshot);
            return localWorld;
        });
        GuiSnapshotRenderState renderState = new GuiSnapshotRenderState(
            snapshot, world, offsetX, offsetY, offsetX + sizeX, offsetY + sizeY, null
        );
        graphics.guiRenderState.addPicturesInPictureState(renderState);
    }
}
