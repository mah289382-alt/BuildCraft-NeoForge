package net.minecraftforge.fml.common.network.simpleimpl;

import net.minecraftforge.fml.relauncher.Side;

/**
 * <b>Porting note:</b> local shim for the removed Forge SimpleImpl networking {@code MessageContext}. Kept for
 * compile compatibility with not-yet-ported BuildCraft networking code (BuildCraft's own
 * {@code buildcraft.lib.net} system, not vanilla networking).
 */
public class MessageContext {
    public final Side side;

    public MessageContext(Side side) {
        this.side = side;
    }
}
