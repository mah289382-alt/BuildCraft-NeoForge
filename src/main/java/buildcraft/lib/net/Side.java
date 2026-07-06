package buildcraft.lib.net;

/** BC-internal replacement for the removed net.minecraftforge.fml.relauncher.Side. */
public enum Side {
    CLIENT,
    SERVER;

    public static Side of(boolean isClient) {
        return isClient ? CLIENT : SERVER;
    }
}
