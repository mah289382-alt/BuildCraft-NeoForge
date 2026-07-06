package net.minecraftforge.common.capabilities;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * <b>Porting note:</b> Part of the local {@link Capability} compatibility shim - see {@link Capability} for
 * details. This re-implements just enough of Forge 1.12.2's {@code CapabilityManager} singleton for
 * {@code buildcraft.api.core.CapabilitiesHelper} to register "typed capability key" instances.
 */
public final class CapabilityManager {

    public static final CapabilityManager INSTANCE = new CapabilityManager();

    private final Map<String, Capability<?>> providers = new IdentityHashMap<>();

    private CapabilityManager() {}

    public <T> void register(Class<T> type, Capability.IStorage<T> storage, Callable<? extends T> factory) {
        String name = type.getName().intern();
        providers.put(name, new Capability<>(name, storage));
    }

    public Map<String, Capability<?>> getProviders() {
        return providers;
    }
}
