/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.energy;

import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

import buildcraft.energy.client.sprite.BCFluidSpriteSource;

/** <b>Porting note:</b> see {@link BCFluidSpriteSource}'s class javadoc for the full picture - 1.12's manual
 * {@code TextureMap}/{@code TextureStitchEvent} atlas-stitching hooks (used here to either register each fluid's
 * texture directly, or - if {@code BCLibConfig.useSwappableSprites} - swap in a runtime-recoloured {@code
 * AtlasSpriteFluid}) have no equivalent at all in the modern declarative/JSON-driven atlas pipeline. The
 * recolouring half is now a real {@link BCFluidSpriteSource} {@code SpriteSource} type, registered here via
 * NeoForge's {@code RegisterSpriteSourcesEvent} (the real, documented extension point for adding custom sprite
 * source types). The plain "just register the fluid's own texture, no recolouring" half needs no registration at
 * all any more - any texture referenced by a {@code Material} (see {@code FluidManager#onRegisterFluidModels})
 * is automatically discovered and stitched into the atlas, no manual {@code registerSprite} step needed.
 *
 * <p><b>Still needed (data, not code, deliberately left for the asset-migration pass):</b> per-fluid-variant
 * entries in {@code assets/buildcraft/atlases/blocks.json} declaring instances of this source type (one per
 * heat-tier/fluid-name combination that needs recolouring, each naming the shared grayscale base texture, the
 * target sprite name, and the {@code colour_light}/{@code colour_dark} values from {@code BCEnergyFluids}'
 * existing data table) - the {@code SpriteSource} type itself is fully implemented and registered; only the
 * data-driven instances are pending. */
public class BCEnergySprites {
    public static final Identifier FLUID_RECOLOUR_ID = Identifier.fromNamespaceAndPath("buildcraft", "fluid_recolour");

    public static void register(IEventBus modBus) {
        modBus.addListener(BCEnergySprites::onRegisterSpriteSources);
    }

    private static void onRegisterSpriteSources(RegisterSpriteSourcesEvent event) {
        event.register(FLUID_RECOLOUR_ID, BCFluidSpriteSource.MAP_CODEC);
    }
}
