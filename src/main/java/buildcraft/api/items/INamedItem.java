package buildcraft.api.items;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> renamed from {@code getName}/{@code setName} to {@code getLabel}/{@code setLabel} - 1.21's
 * {@code Item.getName(ItemStack)} (returning a {@code Component}) makes the old {@code String}-returning
 * {@code getName(ItemStack)} here an unfixable signature clash on any class that needs to implement both. */
public interface INamedItem {
    String getLabel(@Nonnull ItemStack stack);

    boolean setLabel(@Nonnull ItemStack stack, String name);
}
