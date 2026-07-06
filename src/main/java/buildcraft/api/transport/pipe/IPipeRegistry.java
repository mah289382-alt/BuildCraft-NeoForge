package buildcraft.api.transport.pipe;

import java.util.Map;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** <b>Porting note:</b> {@code Identifier} -> {@code Identifier}, {@code Item} -> {@code net.minecraft.world.item.Item}. */
public interface IPipeRegistry {
    PipeDefinition getDefinition(Identifier identifier);

    void registerPipe(PipeDefinition definition);

    /** Maps the given {@link PipeDefinition} to an {@link IItemPipe}. This acts exactly akin to
     * {@link Map#put(Object, Object)}. */
    void setItemForPipe(PipeDefinition definition, @Nullable IItemPipe item);

    IItemPipe getItemForPipe(PipeDefinition definition);

    /** Creates an {@link IItemPipe} for the given {@link PipeDefinition}. If the {@link PipeDefinition} has been
     * registered with {@link #registerPipe(PipeDefinition)} then it will also be registered with
     * {@link #setItemForPipe(PipeDefinition, IItemPipe)}. The item is automatically registered with NeoForge.
     *
     * <p><b>Porting note:</b> the item used to be constructed and returned synchronously, but a registered
     * {@code Item}'s constructor requires the registry to be open (only true for the brief window NeoForge's
     * {@code RegisterEvent} opens for it) - so it's now built lazily, inside the registration supplier, and
     * handed to {@code onCreated} once that supplier actually runs instead of being returned directly. */
    void createItemForPipe(PipeDefinition definition, Consumer<IItemPipe> onCreated);

    /** Identical to {@link #createItemForPipe(PipeDefinition, Consumer)}, but doesn't require registering tags
     * with buildcraft lib in order to register.
     *
     * @param postCreate A function to call in order to setup the item's registry name and unlocalized name. */
    void createUnnamedItemForPipe(PipeDefinition definition, Consumer<Item> postCreate);

    Iterable<PipeDefinition> getAllRegisteredPipes();
}
