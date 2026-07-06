package buildcraft.lib.tile.item;

import java.util.SequencedCollection;

import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import buildcraft.api.inventory.IItemHandlerFiltered;

/** Combines several {@code ResourceHandler<ItemResource>} into one class. Extends NeoForge's {@link
 * CombinedResourceHandler} in order to do this.
 * <p>
 * Also provides {@link IItemHandlerFiltered#getFilter(int)} if the wrapped handlers support it.
 * <p>
 * <b>Porting note:</b> previously extended the deprecated-for-removal {@code CombinedInvWrapper}; its own
 * javadoc names {@code CombinedResourceHandler} as the direct replacement. {@code getHandlerIndex}/{@code
 * getHandlerFromIndex}/{@code getSlotFromIndex} are {@code protected} on the new base class too, so {@link
 * #getFilter(int)}'s logic carries over unchanged bar the renamed accessor ({@code getHandlerIndex} instead of
 * {@code getIndexForSlot}). */
public class CombinedItemHandlerWrapper extends CombinedResourceHandler<ItemResource> implements IItemHandlerFiltered {

    @SafeVarargs
    public CombinedItemHandlerWrapper(ResourceHandler<ItemResource>... itemHandler) {
        super(itemHandler);
    }

    public CombinedItemHandlerWrapper(SequencedCollection<? extends ResourceHandler<ItemResource>> itemHandlers) {
        super(itemHandlers);
    }

    @Override
    public ItemResource getFilter(int slot) {
        int handlerIndex = getHandlerIndex(slot);
        ResourceHandler<ItemResource> handler = getHandlerFromIndex(handlerIndex);
        int innerSlot = getSlotFromIndex(slot, handlerIndex);
        if (handler instanceof IItemHandlerFiltered filtered) {
            return filtered.getFilter(innerSlot);
        }
        return handler.getResource(innerSlot);
    }
}
