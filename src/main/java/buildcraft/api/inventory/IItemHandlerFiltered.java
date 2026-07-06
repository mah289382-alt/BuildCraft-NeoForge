package buildcraft.api.inventory;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * A type of {@code ResourceHandler<ItemResource>} that has a single valid resource per slot, as specified by
 * {@link #getFilter(int)}. Note that any {@code ResourceHandler<ItemResource>} can implement this (even if the
 * filter behaviour is more complex, or their isn't actually a filter at all)
 *
 * <b>Porting note:</b> {@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack},
 * {@code net.minecraftforge.items.IItemHandler} → NeoForge's newer {@code ResourceHandler<ItemResource>} (the
 * old {@code IItemHandler} is deprecated for removal). {@link #getFilter(int)} now returns an {@link
 * ItemResource} (a count-less item+components identity) rather than a full {@code ItemStack}, since that's the
 * natural "what's allowed here" type in the new model.
 */
public interface IItemHandlerFiltered extends ResourceHandler<ItemResource> {

    /** @param slot the slot to test
     * @return The filter in that slot. Will be {@link ItemResource#EMPTY} if this is not filtered to a single
     *         item (for example if this will match against a few resources, or nothing is allowed, or a wide
     *         range of resources are allowed). Will be equal to {@link #getResource(int)} if the slot currently
     *         contains an item. */
    default ItemResource getFilter(int slot) {
        return getResource(slot);
    }
}
