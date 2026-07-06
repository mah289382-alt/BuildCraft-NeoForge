package buildcraft.api.transport.pluggable;

import net.minecraft.resources.Identifier;

/** <b>Porting note:</b> {@code Identifier} -> {@code Identifier}. */
public interface IPluggableRegistry {
    default void register(PluggableDefinition definition) {
        register(definition.identifier, definition);
    }

    void register(Identifier identifier, PluggableDefinition definition);

    PluggableDefinition getDefinition(Identifier identifier);
}
