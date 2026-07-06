package buildcraft.lib.net;

import net.minecraft.world.entity.player.Player;

import net.neoforged.neoforge.network.handling.IPayloadContext;

/** BC-internal stub replacing the removed net.minecraftforge.fml.common.network.simpleimpl.MessageContext.
 *
 * <p>Wraps the NeoForge {@link IPayloadContext} so legacy handlers that cast their context parameter to
 * {@code MessageContext} keep working. {@link #getPlayer()} returns the sending player (server side) or the
 * local client player (client side), matching 1.12's {@code ctx.getServerHandler().player} /
 * client-proxy-player split. */
public class MessageContext {
    public final Side side;
    public final IPayloadContext payloadContext;

    public MessageContext(IPayloadContext payloadContext) {
        this.payloadContext = payloadContext;
        this.side = payloadContext.flow().isServerbound() ? Side.SERVER : Side.CLIENT;
    }

    public MessageContext(Side side) {
        this.side = side;
        this.payloadContext = null;
    }

    public Player getPlayer() {
        return payloadContext == null ? null : payloadContext.player();
    }

    public void reply(IMessage message) {
        if (payloadContext != null) {
            payloadContext.reply(MessageManager.toPayload(message));
        }
    }
}
