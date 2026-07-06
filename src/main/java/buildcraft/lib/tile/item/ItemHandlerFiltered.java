package buildcraft.lib.tile.item;

import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import buildcraft.api.inventory.IItemHandlerFiltered;

import buildcraft.lib.misc.StackUtil;

/** A type of {@link ItemHandlerSimple} that gets it's {@link IItemHandlerFiltered#getFilter(int)} from a given
 * {@code ResourceHandler<ItemResource>} instance. This currently instantiates to having the same {@link
 * ResourceHandler#size() slot count} as the filter.
 * <p>
 * <b>Porting note:</b> the {@code filter} field/constructor parameter used to be typed to the
 * deprecated-for-removal {@code IItemHandler}; migrated to {@code ResourceHandler<ItemResource>}. {@code
 * getSlotLimit(int)} doesn't exist any more (capacity is queried per-resource via {@code getCapacity} in the
 * new model) - overrides {@link #getCapacity} instead. */
public class ItemHandlerFiltered extends ItemHandlerSimple implements IItemHandlerFiltered {
    private final ResourceHandler<ItemResource> filter;
    private final boolean emptyIsAnything;

    public ItemHandlerFiltered(ResourceHandler<ItemResource> filter, boolean emptyIsAnything) {
        super(filter.size());
        this.emptyIsAnything = emptyIsAnything;
        this.filter = filter;
        setChecker((slot, stack) -> {
            ItemStack inSlot = filter.getResource(slot).toStack(1);
            if (inSlot.isEmpty()) {
                return emptyIsAnything;
            } else {
                return StackUtil.canMerge(stack, inSlot);
            }
        });
    }

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        if (emptyIsAnything || !getFilter(index).isEmpty()) {
            return super.getCapacity(index, resource);
        } else {
            return 0;
        }
    }

    @Override
    public ItemResource getFilter(int slot) {
        ItemResource current = getResource(slot);
        if (!current.isEmpty()) {
            return current;
        }
        return filter.getResource(slot);
    }
}
