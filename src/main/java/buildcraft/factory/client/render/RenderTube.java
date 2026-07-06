/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.factory.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserData_BC8.LaserType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;

import buildcraft.factory.tile.TileMiner;

/** Helper composed into other tile renderers (e.g. {@link RenderMiningWell}) to draw the dynamic drill/tube laser.
 * <b>Porting note:</b> the laser's start/end are already absolute world coordinates, and
 * {@link LaserRenderer_BC8#renderLaserDynamic} (via {@code LaserCompiledBuffer}) now subtracts the camera position
 * itself at render time, so there's no longer a need for the old {@code bb.setTranslation(x - from.getX(), ...)}
 * dance - this just passes the absolute positions straight through. */
public class RenderTube {
    private final LaserType laserType;

    public RenderTube(LaserType laserType) {
        this.laserType = laserType;
    }

    public void render(TileMiner tile, float partialTicks, VertexConsumer vc) {
        if (tile.isComplete()) {
            return;
        }

        BlockPos from = tile.getBlockPos();
        double tubeY = from.getY() - tile.getLength(partialTicks);

        Vec3 start = new Vec3(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        Vec3 end = new Vec3(from.getX() + 0.5, tubeY, from.getZ() + 0.5);

        LaserData_BC8 data = new LaserData_BC8(laserType, start, end, 1 / 16.0);
        LaserRenderer_BC8.renderLaserDynamic(data, vc);
    }
}
