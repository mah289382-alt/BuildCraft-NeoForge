/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.pipe;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.google.common.collect.ImmutableList;

import net.minecraft.world.item.Item;
import net.minecraft.resources.Identifier;

import buildcraft.api.core.InvalidInputDataException;
import buildcraft.api.transport.pipe.IItemPipe;
import buildcraft.api.transport.pipe.IPipeRegistry;
import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.transport.item.ItemPipeHolder;

public enum PipeRegistry implements IPipeRegistry {
    INSTANCE;

    private final RegistrationHelper helper = new RegistrationHelper();
    private final Map<Identifier, PipeDefinition> definitions = new HashMap<>();
    private final Map<PipeDefinition, IItemPipe> pipeItems = new IdentityHashMap<>();

    @Override
    public void registerPipe(PipeDefinition definition) {
        definitions.put(definition.identifier, definition);
    }

    @Override
    public void setItemForPipe(PipeDefinition definition, @Nullable IItemPipe item) {
        if (definition == null) {
            throw new NullPointerException("definition");
        }
        if (item == null) {
            pipeItems.remove(definition);
        } else {
            pipeItems.put(definition, item);
        }
    }

    // Porting note: ItemPipeHolder's constructor needs the live, registered BlockPipeHolder instance (for its
    // BlockItem super-constructor call) - Item's own constructor (like Block's/Fluid's) creates an intrusive
    // registry holder immediately, so it can only be constructed once BLOCK's RegisterEvent has fired, not
    // eagerly here in createItemForPipe (called from BCTransportItems#preInit, during mod construction, well
    // before that event - confirmed by an actual "Registry is already frozen" crash when this used to construct
    // eagerly). Construction is therefore deferred into the item-registration supplier itself, and the caller
    // gets the result via onCreated once that supplier actually runs (at the real RegisterEvent) instead of as
    // a direct return value. Every real consumer of BCTransportItems' pipe item fields already runs after that
    // point (recipe/model/tooltip code, all triggered by later events or gameplay) - see BCTransportItems
    // #makePipeItem's own porting note.
    @Override
    public void createItemForPipe(PipeDefinition definition, Consumer<IItemPipe> onCreated) {
        Identifier reg = definition.identifier;
        String tagId = "item.pipe." + reg.getNamespace() + "." + reg.getPath();
        helper.addForcedItem(tagId, () -> {
            ItemPipeHolder item = ItemPipeHolder.createAndTag(definition);
            onCreated.accept(item);
            if (definitions.containsValue(definition)) {
                setItemForPipe(definition, item);
            }
            return item;
        });
    }

    // Porting note: this item has no BC tag (ItemPipeHolder#create leaves id() empty, by design - see this
    // method's own "doesn't require registering tags" javadoc), so it can't go through
    // RegistrationHelper#addForcedItem (which always resolves a tag id via TagManager) - registered directly
    // against the shared DeferredRegister instead, using a name derived from the pipe definition's own
    // identifier. See createItemForPipe's own porting note for why construction is deferred into the supplier.
    @Override
    public void createUnnamedItemForPipe(PipeDefinition definition, Consumer<Item> postCreate) {
        String regName = definition.identifier.getNamespace() + "_" + definition.identifier.getPath();
        RegistrationHelper.ITEMS.register(regName, () -> {
            ItemPipeHolder item = ItemPipeHolder.create(definition);
            postCreate.accept(item);
            if (definitions.containsValue(definition)) {
                setItemForPipe(definition, item);
            }
            return item;
        });
    }

    @Override
    public IItemPipe getItemForPipe(PipeDefinition definition) {
        return pipeItems.get(definition);
    }

    @Override
    @Nullable
    public PipeDefinition getDefinition(Identifier identifier) {
        return definitions.get(identifier);
    }

    @Nonnull
    public PipeDefinition loadDefinition(String identifier) throws InvalidInputDataException {
        PipeDefinition def = getDefinition(Identifier.parse(identifier));
        if (def == null) {
            throw new InvalidInputDataException("Unknown pipe definition " + identifier);
        }
        return def;
    }

    @Override
    public Iterable<PipeDefinition> getAllRegisteredPipes() {
        return ImmutableList.copyOf(definitions.values());
    }
}
