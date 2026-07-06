/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import buildcraft.lib.item.ItemBC_Neptune;

import buildcraft.core.marker.volume.VolumeBox;
import buildcraft.core.marker.volume.WorldSavedDataVolumeBoxes;

public class ItemVolumeBox extends ItemBC_Neptune {
    public ItemVolumeBox(String id) {
        super(id);
    }

    /** <b>Porting note:</b> {@code Item#onItemUse(Player, World, BlockPos, EnumHand, EnumFacing, float, float,
     * float)} (1.12.2) -&gt; {@code Item#useOn(UseOnContext)}, bundling the same info into one object (see
     * {@code TemplateHandlerDefault}/{@code ItemWrench_Neptune} for the same fix). {@code player}/{@code hand}/
     * {@code hitX}/{@code hitY}/{@code hitZ} were already unused here - only the clicked position and face
     * matter for placing a volume box. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        if (world.isClientSide()) {
            return InteractionResult.PASS;
        }

        BlockPos offset = context.getClickedPos().relative(context.getClickedFace());

        WorldSavedDataVolumeBoxes volumeBoxes = WorldSavedDataVolumeBoxes.get(world);
        VolumeBox current = volumeBoxes.getVolumeBoxAt(offset);

        if (current == null) {
            volumeBoxes.addVolumeBox(offset);
            volumeBoxes.markDirty();
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.FAIL;
    }
}
