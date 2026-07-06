/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.api.enums.EnumSpring;
import buildcraft.api.properties.BuildCraftProperties;
import buildcraft.core.BCCoreBlocks;

import java.util.Random;

// TODO: Re-implement using 1.21 world generation (PlacedFeature/ConfiguredFeature/BiomeModifier)
// The old PopulateChunkEvent/TerrainGen API no longer exists in NeoForge 1.21.
public class SpringPopulate {

    public static void doPopulate(Level world, Random random, int x, int z) {
        if (world.dimension() == Level.NETHER || world.dimension() == Level.END) {
            return;
        }

        if (!EnumSpring.WATER.canGen) {
            return;
        }

        if (random.nextFloat() > 0.025f) {
            return;
        }

        int posX = x + random.nextInt(16);
        int posZ = z + random.nextInt(16);

        for (int i = 0; i < 5; i++) {
            BlockPos pos = new BlockPos(posX, i, posZ);
            Block candidate = world.getBlockState(pos).getBlock();

            if (candidate != Blocks.BEDROCK) {
                continue;
            }

            int y = i > 0 ? i : i - 1;

            BlockState springState = BCCoreBlocks.spring.get().defaultBlockState();
            springState = springState.setValue(BuildCraftProperties.SPRING_TYPE, EnumSpring.WATER);

            world.setBlock(new BlockPos(posX, y, posZ), springState, 3);

            for (int j = y + 2; j < world.getHeight(); j++) {
                if (world.getBlockState(new BlockPos(posX, j, posZ)).isAir()) {
                    break;
                } else {
                    world.setBlock(new BlockPos(posX, j, posZ), Blocks.WATER.defaultBlockState(), 3);
                }
            }

            break;
        }
    }
}
