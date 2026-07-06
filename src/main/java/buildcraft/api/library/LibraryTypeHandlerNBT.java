package buildcraft.api.library;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}, {@code CompoundTag} →
 * {@code CompoundTag}. */
public abstract class LibraryTypeHandlerNBT extends LibraryTypeHandler {
    public LibraryTypeHandlerNBT(String extension) {
        super(extension);
    }

    public abstract ItemStack load(ItemStack stack, CompoundTag nbt);

    public abstract boolean store(ItemStack stack, CompoundTag nbt);
}
