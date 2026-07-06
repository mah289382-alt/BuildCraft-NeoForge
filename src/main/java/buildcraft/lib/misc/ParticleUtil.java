/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import javax.annotation.Nullable;

import net.minecraft.world.item.DyeColor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import buildcraft.lib.particle.ParticlePipes;
import buildcraft.lib.particle.ParticlePosition;

public class ParticleUtil {
    public static void showChangeColour(Level world, Vec3 pos, @Nullable DyeColor colour) {
        if (colour == null) {
            showWaterParticles(world, pos);
        }
    }

    private static void showWaterParticles(Level world, Vec3 pos) {

    }

    public static void showTempPower(Level world, BlockPos pos, Direction face, long microJoules) {
        // Porting note: Level#spawnParticle(...) is gone - it was always a client-only operation (particles
        // are purely a rendering concern), now only available on ClientLevel#addParticle(ParticleOptions,
        // double, double, double, double, double, double) with the same parameter shape.
        if (!(world instanceof ClientLevel clientLevel)) {
            return;
        }
        double x = pos.getX() + 0.5 + face.getStepX() * 0.5;
        double y = pos.getY() + 0.5 + face.getStepY() * 0.5;
        double z = pos.getZ() + 0.5 + face.getStepZ() * 0.5;

        Vec3 startingMotion = new Vec3(face.getUnitVec3i());
        startingMotion = VecUtil.scale(startingMotion, 0.05);

        ParticlePosition nPos = new ParticlePosition(new Vec3(x, y, z), startingMotion);

        for (ParticlePosition pp : ParticlePipes.DUPLICATE_SPREAD.pipe(nPos)) {
            clientLevel.addParticle(ParticleTypes.FLAME, x, y, z, pp.motion.x, pp.motion.y, pp.motion.z);
        }
    }
}
