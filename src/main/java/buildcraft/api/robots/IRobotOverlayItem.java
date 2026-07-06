package buildcraft.api.robots;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.world.item.ItemStack;


/** <b>Porting note:</b> {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}, {@code Side}/{@code SideOnly}
 * → local shims. */
public interface IRobotOverlayItem {
    boolean isValidRobotOverlay(ItemStack stack);


    void renderRobotOverlay(ItemStack stack, TextureManager textureManager);
}
