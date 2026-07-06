/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.tile.item;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** A form of {@code ResourceHandler<ItemResource>} that provides insertion-checking functionality via
 * {@link StackInsertionChecker}.
 * <p>
 * <b>Porting note:</b> previously extended the now-deprecated-for-removal {@code IItemHandler}. Migrated to
 * NeoForge's newer transfer API ({@code ResourceHandler<ItemResource>}), which is transactional (every
 * {@code insert}/{@code extract} call takes a {@code TransactionContext} and only commits if the surrounding
 * {@code Transaction} is committed) rather than directly mutative. */
public interface IItemHandlerAdv extends ResourceHandler<ItemResource>, StackInsertionChecker {}
