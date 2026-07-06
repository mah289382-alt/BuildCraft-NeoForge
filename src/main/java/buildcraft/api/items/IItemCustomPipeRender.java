package buildcraft.api.items;

import net.minecraft.world.item.ItemStack;


/** <b>Porting note:</b> {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}, {@code Side}/{@code SideOnly}
 * → {@code Dist}/{@code OnlyIn}. */
public interface IItemCustomPipeRender {
    float getPipeRenderScale(ItemStack stack);

    /** @return False to use the default renderer, true otherwise. */

    boolean renderItemInPipe(ItemStack stack, double x, double y, double z);
}
