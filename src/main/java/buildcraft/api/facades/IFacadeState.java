package buildcraft.api.facades;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** <b>Porting note:</b> {@code BlockState} → {@code BlockState}, {@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack}. */
public interface IFacadeState {
    boolean isTransparent();

    BlockState getBlockState();

    ItemStack getRequiredStack();
}
