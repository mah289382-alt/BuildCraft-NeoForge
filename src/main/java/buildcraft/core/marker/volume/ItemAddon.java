/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.marker.volume;

import org.apache.commons.lang3.tuple.Pair;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import buildcraft.lib.item.ItemBC_Neptune;

/** <b>Porting note:</b> {@code Level} -> {@code Level}, {@code Player} -> {@code Player}, {@code InteractionHand} ->
 * {@code InteractionHand}, {@code Level#isRemote} -> {@code Level#isClientSide()} (the field is {@code private}
 * now - {@code isRemote}/{@code isClientSide} used to be a public field in 1.12.2, now it's only reachable
 * through the method), {@code Player#getHeldItem} -> {@code Player#getItemInHand}. {@code
 * ActionResult<ItemStack>}/{@code InteractionResult} -> {@code InteractionResult} (no longer wraps the
 * resulting {@link net.minecraft.world.item.ItemStack}).
 * <p>
 * {@code net.minecraft.world.item} is {@code @NullMarked} (JSpecify) upstream, but this codebase doesn't use
 * JSpecify annotations elsewhere - adopting it package-wide is out of scope for this port, so the resulting
 * "override doesn't repeat the @NullMarked contract" nags are suppressed here rather than mixing annotation
 * systems for just this one class (same choice already made for {@code Tank}/{@code ItemHandlerSimple}). */
@SuppressWarnings("NullableProblems")
public abstract class ItemAddon extends ItemBC_Neptune {
    public ItemAddon(String id) {
        super(id);
    }

    public abstract Addon createAddon();

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand) {
        if (world.isClientSide()) {
            return InteractionResult.PASS;
        }

        WorldSavedDataVolumeBoxes volumeBoxes = WorldSavedDataVolumeBoxes.get(world);
        Pair<VolumeBox, EnumAddonSlot> selectingVolumeBoxAndSlot = EnumAddonSlot.getSelectingVolumeBoxAndSlot(
            player,
            volumeBoxes.volumeBoxes
        );
        VolumeBox volumeBox = selectingVolumeBoxAndSlot.getLeft();
        EnumAddonSlot slot = selectingVolumeBoxAndSlot.getRight();
        if (volumeBox != null && slot != null) {
            if (!volumeBox.addons.containsKey(slot)) {
                Addon addon = createAddon();
                if (addon.canBePlaceInto(volumeBox)) {
                    addon.volumeBox = volumeBox;
                    volumeBox.addons.put(slot, addon);
                    volumeBox.addons.get(slot).onAdded();
                    volumeBoxes.markDirty();
                    return InteractionResult.SUCCESS;
                }
            }
        }

        return InteractionResult.PASS;
    }
}
