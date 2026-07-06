/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.statements;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;

import com.google.common.collect.ImmutableList;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;


import buildcraft.api.core.render.ISprite;

/**
 * <b>Porting note:</b> {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}, {@code CompoundTag} →
 * {@code CompoundTag}, {@code TooltipFlag} → {@code TooltipFlag}, {@code ChatFormatting} → {@code ChatFormatting},
 * {@code Side}/{@code SideOnly} → local shims. {@code ItemStack.areItemStacksEqual}/{@code areItemStackTagsEqual} →
 * {@code ItemStack.isSameItemSameComponents}. {@code ItemStack.writeToNBT}/{@code new ItemStack(CompoundTag)} →
 * {@code ItemStack.OPTIONAL_CODEC} with {@code NbtOps.INSTANCE} (registry-free encode/decode).
 * {@code stack.getTooltip(player, flag)} → {@code stack.getTooltipLines(Item.TooltipContext.EMPTY, player, flag)}
 * (returns {@code List<Component>}, converted to {@code List<String>}). {@code rarity.rarityColor} →
 * {@code rarity.getRarity().color()}.
 */
public class StatementParameterItemStack implements IStatementParameter {
    // needed because ItemStack.EMPTY doesn't have @Nonnull applied to it :/
    @Nonnull
    private static final ItemStack EMPTY_STACK;

    /** Immutable parameter that has the {@link ItemStack#EMPTY} as it's {@link #stack}. */
    public static final StatementParameterItemStack EMPTY;

    static {
        ItemStack stack = ItemStack.EMPTY;
        if (stack == null) throw new Error("Somehow ItemStack.EMPTY was null!");
        EMPTY_STACK = stack;
        EMPTY = new StatementParameterItemStack();
    }

    @Nonnull
    protected final ItemStack stack;

    public StatementParameterItemStack() {
        stack = EMPTY_STACK;
    }

    public StatementParameterItemStack(@Nonnull ItemStack stack) {
        this.stack = stack;
    }

    public StatementParameterItemStack(CompoundTag nbt) {
        Tag stackTag = nbt.get("stack");
        ItemStack read = stackTag == null ? ItemStack.EMPTY
            : ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, stackTag).result().orElse(ItemStack.EMPTY);
        if (read.isEmpty()) {
            stack = EMPTY_STACK;
        } else {
            stack = read;
        }
    }

    @Override
    public void writeToNbt(CompoundTag compound) {
        if (!stack.isEmpty()) {
            ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, stack)
                .result()
                .ifPresent(tag -> compound.put("stack", tag));
        }
    }

    @Override
    public ISprite getSprite() {
        return null;
    }

    @Override
    @Nonnull
    public ItemStack getItemStack() {
        return stack;
    }

    @Override
    public StatementParameterItemStack onClick(
        IStatementContainer source, IStatement stmt, ItemStack stack, StatementMouseClick mouse
    ) {
        if (stack.isEmpty()) {
            return EMPTY;
        } else {
            ItemStack newStack = stack.copy();
            newStack.setCount(1);
            return new StatementParameterItemStack(newStack);
        }
    }

    @Override
    public boolean equals(Object object) {
        if (object instanceof StatementParameterItemStack) {
            StatementParameterItemStack param = (StatementParameterItemStack) object;

            return ItemStack.isSameItemSameComponents(stack, param.stack);
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(stack);
    }

    @Override

    public String getDescription() {
        throw new UnsupportedOperationException("Don't call getDescription directly!");
    }

    @Override

    public List<String> getTooltip() {
        if (stack.isEmpty()) {
            return ImmutableList.of();
        }
        List<String> tooltip = new ArrayList<>(stack.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL)
            .stream()
            .map(c -> c.getString())
            .collect(Collectors.toList()));
        if (!tooltip.isEmpty()) {
            tooltip.set(0, stack.getRarity().color() + tooltip.get(0));
            for (int i = 1; i < tooltip.size(); i++) {
                tooltip.set(i, ChatFormatting.GRAY + tooltip.get(i));
            }
        }
        return tooltip;
    }

    @Override
    public String getUniqueTag() {
        return "buildcraft:stack";
    }

    @Override
    public IStatementParameter rotateLeft() {
        return this;
    }

    @Override
    public IStatementParameter[] getPossible(IStatementContainer source) {
        return null;
    }
}
