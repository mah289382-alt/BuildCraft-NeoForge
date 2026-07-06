package buildcraft.api.transport.pipe;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** <b>Porting note:</b> {@code LivingEntity} -> {@code LivingEntity}, {@code ItemStack} ->
 * {@code net.minecraft.world.item.ItemStack}.
 *
 * Called when a pipe block is placed by a living entity. */
public class PipeEventPlaced extends PipeEvent {

    public final LivingEntity placer;
    public final ItemStack placeStack;

    public PipeEventPlaced(IPipeHolder holder, LivingEntity placer, ItemStack placeStack) {
        super(holder);
        this.placer = placer;
        this.placeStack = placeStack;
    }
}
