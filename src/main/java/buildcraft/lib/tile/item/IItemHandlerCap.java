/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.tile.item;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** A {@code ResourceHandler<ItemResource>} marker interface used purely so {@link
 * buildcraft.lib.misc.CapUtil#CAP_ITEMS} has a distinctly-named {@code Class} to register under (BC's local
 * capability shim keys its registry by class name, and the generic, type-erased {@code ResourceHandler.class}
 * would collide with a future {@code CAP_FLUIDS} migration - see {@code CapUtil}'s own class javadoc).
 * <p>
 * Deliberately weaker than {@link IItemHandlerAdv} (no {@link StackInsertionChecker}) - what {@code
 * ItemHandlerManager} actually exposes through this capability is sometimes a plain combined/wrapped {@code
 * ResourceHandler<ItemResource>} with no checker semantics at all, matching the original 1.12 behaviour where
 * this capability was typed to the equally-checker-less {@code IItemHandler}. Nothing needs to genuinely
 * implement this interface - {@code Capability#cast} never performs a runtime {@code instanceof} check, so it
 * exists purely as a compile-time/registration-time type label. */
public interface IItemHandlerCap extends ResourceHandler<ItemResource> {}
