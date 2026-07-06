/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.core;

// Recipes are fully data-driven in 1.21 — RegistryEvent.Register<Recipe>, ShapelessOreRecipe,
// and OreDictionary are all removed. All recipes below must be ported to JSON files under
// src/main/resources/data/buildcraft/recipe/:
//
//   paintbrush (shaped)                   → paintbrush.json
//   paintbrush_<colour> x16 (shapeless)   → paintbrush_<colour>.json  (use item tags for dyes)
//   decorated/laser_back (shaped)         → decorated_laser_back.json
//
// The assembly recipe for the list item is handled separately once the assembly recipe system is ported.

public class BCCoreRecipes {
    public static void fmlPreInit() {
        // No-op: recipes are now loaded from data/buildcraft/recipe/ JSON files.
    }
}
