/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.list;

import java.util.EnumSet;

import javax.annotation.Nonnull;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import buildcraft.api.lists.ListMatchHandler;

/** <b>Porting note:</b> 1.12's {@code Item#isValidArmor(stack, slot, player)} (a per-slot, player-context-aware
 * check) is gone - which {@link EquipmentSlot} an item equips into is now plain {@link ItemStack} data, the
 * {@link Equippable} data component, with no player context needed at all. This also means the old fake-player
 * lookup ({@code BCLibProxy.getClientPlayer()} / {@code DimensionManager.getWorld(0)} /
 * {@code BuildCraftAPI.fakePlayerProvider}) that existed purely to satisfy {@code isValidArmor}'s player
 * parameter is no longer needed. */
public class ListMatchHandlerArmor extends ListMatchHandler {
    private static EnumSet<EquipmentSlot> getArmorTypes(ItemStack stack) {
        EnumSet<EquipmentSlot> types = EnumSet.noneOf(EquipmentSlot.class);
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null && equippable.slot().isArmor()) {
            types.add(equippable.slot());
        }
        return types;
    }

    @Override
    public boolean matches(Type type, @Nonnull ItemStack stack, @Nonnull ItemStack target, boolean precise) {
        if (type == Type.TYPE) {
            EnumSet<EquipmentSlot> armorTypeIDSource = getArmorTypes(stack);
            if (!armorTypeIDSource.isEmpty()) {
                EnumSet<EquipmentSlot> armorTypeIDTarget = getArmorTypes(target);
                if (precise) {
                    return armorTypeIDSource.equals(armorTypeIDTarget);
                } else {
                    armorTypeIDSource.removeAll(EnumSet.complementOf(armorTypeIDTarget));
                    return !armorTypeIDSource.isEmpty();
                }
            }
        }
        return false;
    }

    @Override
    public boolean isValidSource(Type type, @Nonnull ItemStack stack) {
        return !getArmorTypes(stack).isEmpty();
    }
}
