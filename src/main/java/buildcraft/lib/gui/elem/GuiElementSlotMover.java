package buildcraft.lib.gui.elem;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.Slot;

import buildcraft.lib.expression.api.IExpressionNode.INodeBoolean;
import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.GuiElementSimple;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;
import buildcraft.lib.gui.slot.IActivatableSlot;

/** <b>Porting note:</b> {@code Slot.x}/{@code Slot.y} are {@code public final} in 1.21 (set once at construction,
 * no setters) - moving a slot off-screen to hide it, like the 1.12 version of this class did, is no longer
 * possible. The modern equivalent of "hide and disable" a slot is {@link Slot#isActive()}, so this now toggles
 * that instead via {@link IActivatableSlot} (a no-op if {@code toMove} doesn't implement it). */
public class GuiElementSlotMover extends GuiElementSimple {

    public final INodeBoolean visible;
    public final Slot toMove;

    public GuiElementSlotMover(BuildCraftGui gui, IGuiPosition pos, INodeBoolean visible, Slot toMove) {
        super(gui, IGuiArea.create(pos, 18, 18));
        this.visible = visible;
        this.toMove = toMove;
    }

    @Override
    public void drawBackground(GuiGraphicsExtractor graphics, float partialTicks) {
        if (toMove instanceof IActivatableSlot activatable) {
            activatable.setActive(visible.evaluate());
        }
    }
}
