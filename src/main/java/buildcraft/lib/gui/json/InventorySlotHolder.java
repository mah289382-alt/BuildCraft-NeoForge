package buildcraft.lib.gui.json;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/** <b>Porting note:</b> the {@code IItemHandler}-based constructor used to match slots by {@code
 * SlotItemHandler#getItemHandler()} (deprecated for removal). Migrated to match against {@link
 * ResourceHandlerSlot#getResourceHandler()} instead. */
public class InventorySlotHolder {

    public final Slot[] slots;

    public InventorySlotHolder(AbstractContainerMenu container, Container inventory) {
        List<Slot> list = new ArrayList<>();
        for (Slot s : container.slots) {
            if (s.container == inventory) {
                list.add(s);
            }
        }
        slots = list.toArray(new Slot[0]);
    }

    public InventorySlotHolder(AbstractContainerMenu container, ResourceHandler<ItemResource> inventory) {
        List<Slot> list = new ArrayList<>();
        for (Slot s : container.slots) {
            if (s instanceof ResourceHandlerSlot rhs && rhs.getResourceHandler() == inventory) {
                list.add(s);
            }
        }
        slots = list.toArray(new Slot[0]);
    }
}
