package buildcraft.api.items;

import javax.annotation.Nonnull;

import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}. */
public interface IList extends INamedItem {
    boolean matches(@Nonnull ItemStack stackList, @Nonnull ItemStack item);
}
