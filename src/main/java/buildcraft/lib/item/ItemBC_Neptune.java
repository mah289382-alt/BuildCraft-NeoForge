/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import buildcraft.lib.registry.TagManager;
import buildcraft.lib.registry.TagManager.EnumTagType;

/** <b>Porting note:</b> 1.12's {@code Item.getUnlocalizedName(ItemStack)} (overridable, per-stack translation key)
 * has no modern equivalent - vanilla's {@code Item.getDescriptionId()} is {@code final} and has no
 * {@code ItemStack} overload any more. {@code getUnlocalizedName(ItemStack)} is kept as a plain (non-override)
 * virtual method here so that subclasses needing a per-stack key (e.g. {@code ItemBlockBCMulti}) still have a
 * real method to override. */
public class ItemBC_Neptune extends Item implements IItemBuildCraft {
    /** The tag used to identify this in the {@link TagManager} */
    public final String id;

    public ItemBC_Neptune(String id) {
        this(id, new Item.Properties());
    }

    public ItemBC_Neptune(String id, Item.Properties properties) {
        super(applyRegistryId(properties, id));
        this.id = id;
        init();
    }

    @Override
    public String id() {
        return id;
    }

    public String getUnlocalizedName(ItemStack stack) {
        return getDescriptionId();
    }

    // Porting note: Item's constructor calls Properties#effectiveDescriptionId(), which throws "Item id not
    // set" unless Properties#setId(...) was called first - see BlockBCBase_Neptune#applyRegistryId's own
    // porting note for the full explanation (the same gap, mirrored on the item side: NeoForge only sets this
    // automatically via its own registerItem(...)-style convenience overloads, not the plain Supplier<Item> one
    // used by every BuildCraft item registration).
    public static Item.Properties applyRegistryId(Item.Properties properties, String id) {
        if (id != null && !id.isEmpty()) {
            String regName = TagManager.getTag(id, EnumTagType.REGISTRY_NAME);
            properties.setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("buildcraft", regName)));
        }
        return properties;
    }
}
