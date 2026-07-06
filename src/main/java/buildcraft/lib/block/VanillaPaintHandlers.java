/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.block;

/**
 * Registers BuildCraft paint handlers for vanilla dye-colourable blocks (glass, clay, etc.).
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code BlockColored}, {@code BlockStainedGlass}, {@code BlockStainedGlassPane} and their
 *       {@code COLOR} properties ({@code Property<DyeColor>}) no longer exist.
 *       In 1.13+ these are all separate block types (e.g. {@code Blocks.WHITE_STAINED_GLASS}) — the
 *       colour is encoded in the block's registry name, not a block state property.</li>
 *   <li>{@code BlockState} → {@code BlockState} (same concept, moved package).</li>
 *   <li>{@code Property<DyeColor>} → {@code net.minecraft.world.level.block.state.properties.EnumProperty<DyeColor>}.</li>
 *   <li>{@code DyeColor} → {@code net.minecraft.world.item.DyeColor}.</li>
 *   <li>{@code InteractionResult} → {@code InteractionResult}.</li>
 *   <li>The paint handler concept ({@code ICustomPaintHandler} / {@code CustomPaintHelper}) is a BC-internal
 *       API; the handlers themselves need rewriting to match the "flattened" block palette.</li>
 * </ul>
 *
 * <p><b>Status:</b> stubbed — {@code fmlInit()} is a no-op until handlers are rewritten for the flat block model.
 */
public class VanillaPaintHandlers {

    public static void fmlInit() {
        // TODO: rewrite for flattened (1.13+) block model — stained variants are now separate blocks,
        // not block states. Each coloured variant needs its own handler entry:
        // e.g. Blocks.WHITE_STAINED_GLASS → Blocks.ORANGE_STAINED_GLASS, etc.
        // CustomPaintHelper.INSTANCE.registerHandler(...) signature may also need updating.
    }
}
