/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib.item;

import buildcraft.lib.registry.TagManager;

/**
 * Marker interface for BuildCraft items, providing access to the TagManager ID used to look up registry name,
 * translation key, creative tab, and model location.
 *
 * <p><b>Porting note (Forge 1.12 → NeoForge 1.21+):</b>
 * The original {@code init()} method called {@code setUnlocalizedName()}, {@code setRegistryName()}, and
 * {@code setCreativeTab()} on the item during construction. None of these exist in modern MC/NeoForge:
 * <ul>
 *   <li>Registry names are set at registration time via {@code DeferredRegister.register(name, supplier)}.</li>
 *   <li>Translation keys are handled automatically (format: {@code item.modid.registrypath}) via lang JSON files.</li>
 *   <li>Creative tab membership is handled via {@code BuildCreativeModeTabContentsEvent} on the mod bus.</li>
 *   <li>Per-damage model variants ({@code ModelLoader.setCustomModelResourceLocation}) no longer exist;
 *       models are defined by {@code assets/modid/models/item/registryname.json}.</li>
 * </ul>
 * The {@code OREDICT_NAME} tag type is kept for future use as a datapack tag equivalent.
 */
public interface IItemBuildCraft {
    /** The TagManager ID for this item (e.g. {@code "item.guide"}). Used to look up registry/locale/tab/model tags. */
    String id();

    /**
     * Hook called after construction. No-op in the new system — registration, locale, and tab assignment are
     * all handled externally. Subclasses may override for item-specific post-construction setup.
     */
    default void init() {
        // Registration, locale, and creative-tab setup are handled by DeferredRegister + lang JSON +
        // BuildCreativeModeTabContentsEvent. Nothing to do here.
    }
}
