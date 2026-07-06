package net.minecraftforge.common.capabilities;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b> Forge's old {@code Capability<T>} /
 * {@code CapabilityManager} / {@code @CapabilityInject} system was removed entirely from NeoForge, replaced by
 * the typed {@code BlockCapability}/{@code EntityCapability}/{@code ItemCapability} registries.
 * <p>
 * Rewriting BuildCraft's pervasive use of the old {@code Capability<T>} token + {@code ICapabilityProvider}
 * pattern to the new system is a large, separate task. To keep the existing (1.12.2-style) BuildCraft API and
 * implementation code compiling and behaviourally identical in the meantime, this is a small local shim that
 * re-implements just enough of the old {@code net.minecraftforge.common.capabilities} package for BuildCraft's
 * own code to use as an internal "typed capability key" mechanism. It is not wired into NeoForge's capability
 * dispatch (e.g. {@code RegisterCapabilitiesEvent}) - that wiring is a follow-up task once each module is
 * ported.
 *
 * @param <T> The type of object that this capability provides.
 */
public class Capability<T> {

    private final String name;
    private final IStorage<T> storage;

    Capability(String name, IStorage<T> storage) {
        this.name = name;
        this.storage = storage;
    }

    public String getName() {
        return name;
    }

    public IStorage<T> getStorage() {
        return storage;
    }

    @Override
    public String toString() {
        return "Capability[" + name + "]";
    }

    /** Porting note: convenience helper re-added from 1.12.2's {@code Capability#cast}, used by capability provider
     * implementations to safely cast a (possibly null) instance to this capability's type. */
    @SuppressWarnings("unchecked")
    @Nullable
    public T cast(@Nullable Object instance) {
        return (T) instance;
    }

    /** Porting note: {@code NBTBase} → {@code Tag}, {@code EnumFacing} → {@code Direction}. */
    public interface IStorage<T> {
        @Nullable
        Tag writeNBT(Capability<T> capability, T instance, @Nullable Direction side);

        void readNBT(Capability<T> capability, T instance, @Nullable Direction side, Tag nbt);
    }
}
