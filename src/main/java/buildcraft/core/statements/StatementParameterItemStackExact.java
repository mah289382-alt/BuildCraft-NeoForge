/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.statements;

import java.util.Objects;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import buildcraft.api.core.render.ISprite;
import buildcraft.api.statements.IStatement;
import buildcraft.api.statements.IStatementContainer;
import buildcraft.api.statements.IStatementParameter;
import buildcraft.api.statements.StatementMouseClick;

import buildcraft.lib.misc.StackUtil;

public class StatementParameterItemStackExact implements IStatementParameter {
    protected ItemStack stack;

    @Nonnull
    @Override
    public ItemStack getItemStack() {
        return StackUtil.EMPTY;
    }

    @Override
    public StatementParameterItemStackExact onClick(IStatementContainer source, IStatement stmt, ItemStack stack, StatementMouseClick mouse) {
        if (stack != null) {
            if (areItemsEqual(this.stack, stack)) {
                if (mouse.getButton() == 0) {
                    this.stack.setCount(this.stack.getCount() + ((mouse.isShift()) ? 16 : 1));
                    if (this.stack.getCount() > 64) {
                        this.stack.setCount(64);
                    }
                } else {
                    this.stack.setCount(this.stack.getCount() - ((mouse.isShift()) ? 16 : 1));
                    if (this.stack.getCount() < 0) {
                        this.stack.setCount(0);
                    }
                }
            } else {
                this.stack = stack.copy();
            }
        } else {
            if (this.stack != null) {
                if (mouse.getButton() == 0) {
                    this.stack.setCount(this.stack.getCount() + ((mouse.isShift()) ? 16 : 1));
                    if (this.stack.getCount() > 64) {
                        this.stack.setCount(64);
                    }
                } else {
                    this.stack.setCount(this.stack.getCount() - ((mouse.isShift()) ? 16 : 1));
                    if (this.stack.getCount() < 0) {
                        this.stack = null;
                    }
                }
            }
        }
        return this;
    }

    /** <b>Porting note:</b> {@code ItemStack#writeToNBT(CompoundTag)}/{@code new ItemStack(CompoundTag)} (1.12.2)
     * don't exist anymore - {@link ItemStack#OPTIONAL_CODEC} is the modern replacement (same one already used
     * elsewhere in this port, e.g. {@code ItemHandlerSimple#deserializeNBT}). */
    @Override
    public void writeToNbt(CompoundTag compound) {
        if (stack != null) {
            CompoundTag tagCompound = (CompoundTag) ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow();
            compound.put("stack", tagCompound);
        }
    }

    public static StatementParameterItemStackExact readFromNbt(CompoundTag nbt) {
        StatementParameterItemStackExact param = new StatementParameterItemStackExact();
        param.stack = ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, nbt.getCompoundOrEmpty("stack"))
            .result().orElse(null);
        return param;
    }

    @Override
    public boolean equals(Object object) {
        if (object instanceof StatementParameterItemStackExact param) {
            return areItemsEqual(stack, param.stack);
        } else {
            return false;
        }
    }

    /** <b>Porting note:</b> {@code ItemStack#isItemEqual(ItemStack)} (1.12.2, item type only) and {@code
     * ItemStack.areItemStackTagsEqual(ItemStack, ItemStack)} (NBT tags only) don't exist anymore - together they
     * are exactly what {@link ItemStack#isSameItemSameComponents} checks (item type + data components, the
     * modern replacement for NBT tags). */
    private static boolean areItemsEqual(ItemStack stack1, ItemStack stack2) {
        if (stack1 != null) {
            return stack2 != null && ItemStack.isSameItemSameComponents(stack1, stack2);
        } else {
            return stack2 == null;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(stack);
    }

    @Override
    public String getDescription() {
        if (stack != null) {
            return stack.getDisplayName().getString();
        } else {
            return "";
        }
    }

    @Override
    public String getUniqueTag() {
        return "buildcraft:stackExact";
    }

    @Override
    public IStatementParameter rotateLeft() {
        return this;
    }

    @Override
    public ISprite getSprite() {
        // What's rendered is not a sprite but the actual stack itself
        return null;
    }

    @Override
    public IStatementParameter[] getPossible(IStatementContainer source) {
        return null;
    }
}
