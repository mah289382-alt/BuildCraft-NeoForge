package net.minecraftforge.fml.relauncher;

/**
 * <b>Porting note:</b> {@code net.minecraftforge.fml.relauncher.Side} no longer exists in NeoForge 1.21+ (the
 * logical side concept is now represented by {@code net.neoforged.api.distmarker.Dist} / {@code LogicalSide}).
 * This is a local shim re-creating the 1.12.2 enum so that existing BuildCraft networking code (which is not yet
 * ported to the new networking system) continues to compile unchanged.
 */
public enum Side {
    CLIENT,
    SERVER;

    public boolean isServer() {
        return !isClient();
    }

    public boolean isClient() {
        return this == CLIENT;
    }
}
