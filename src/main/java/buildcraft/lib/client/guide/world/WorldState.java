/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide.world;

import java.util.List;

import net.minecraft.world.phys.Vec3;

import com.google.common.collect.ImmutableList;

public class WorldState {
    private final Vec3 cameraPos;
    private final double cameraYaw, cameraPitch;
    // private final Vec3i size;
    // private final FakeWorld world;
    private final List<WorldLabel> labels;

    public WorldState(WorldInfo info) {
        // BlueprintBase blueprint = BlueprintBase.loadBluePrint(NBTUtils.load(info.getSchematic()));
        // this.size = blueprint.size;
        // if (blueprint instanceof Blueprint) {
        // this.world = new FakeWorld((Blueprint) blueprint);
        // } else {
        // this.world = new FakeWorld((Template) blueprint, Blocks.BRICK_BLOCK.defaultBlockState());
        // }
        this.labels = ImmutableList.copyOf(info.labels);
        // Porting note: 1.12's javax.vecmath.Vector3f required a manual float-array conversion here
        // ("Utils.convertFloat") - WorldInfo.cameraPos/cameraFacing are already the modern double-based Vec3, so
        // no conversion is needed and there's no longer a reason for this to be null.
        this.cameraPos = info.cameraPos;

        double xDiff = cameraPos.x - info.cameraFacing.x;
        double yDiff = cameraPos.y - info.cameraFacing.y;
        double zDiff = cameraPos.z - info.cameraFacing.z;

        double opposite = Math.abs(yDiff);
        double adjacent = Math.sqrt(xDiff * xDiff + zDiff * zDiff);

        cameraPitch = Math.atan2(adjacent, opposite);
        cameraYaw = Math.atan2(zDiff, xDiff) - Math.PI / 2;

    }
}
