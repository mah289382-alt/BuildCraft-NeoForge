package buildcraft.lib.gui;

import net.minecraft.world.entity.player.Player;

import buildcraft.api.transport.pipe.IPipeHolder;

public abstract class ContainerPipe extends ContainerBC_Neptune {

    public final IPipeHolder pipeHolder;

    /** <b>Porting note:</b> {@code windowId} is the server-allocated containerId forwarded from {@code
     * ContainerBC_Neptune} - see its Javadoc. */
    public ContainerPipe(int windowId, Player player, IPipeHolder pipeHolder) {
        super(windowId, player);
        this.pipeHolder = pipeHolder;
    }

    // Porting note: AbstractContainerMenu#canInteractWith(Player) was renamed to #stillValid(Player).
    @Override
    public final boolean stillValid(Player player) {
        return pipeHolder.canPlayerInteract(player);
    }
}
