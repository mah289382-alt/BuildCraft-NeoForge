/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.Equippable;

import buildcraft.lib.item.ItemBC_Neptune;

public class ItemGoggles extends ItemBC_Neptune {

    public ItemGoggles(String id) {
        super(id, new Properties().component(
            DataComponents.EQUIPPABLE,
            Equippable.builder(EquipmentSlot.HEAD)
                .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
                .setDamageOnHurt(false)
                .build()
        ));
    }
}
