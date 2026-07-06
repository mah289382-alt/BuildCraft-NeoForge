/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import buildcraft.api.core.BCDebugging;

/**
 * <b>Porting note (Forge 1.12.2 -> NeoForge 1.21+):</b> This used to register a {@code WorldEventListenerAdapter}
 * that hooked {@code markBlockRangeForRenderUpdate} to log stack traces of BC callers, for debugging excessive
 * render-update calls. That method no longer exists (render-update notifications were removed from
 * {@code IWorldEventListener}, which itself no longer exists), and {@link buildcraft.lib.world.WorldEventListeners}
 * only forwards block-update notifications, not render-range updates. There's no equivalent hook in modern MC, so
 * this debug tool is now a no-op.
 */
public class DebuggingTools {
    public static final boolean ENABLE = BCDebugging.shouldDebugComplex("lib.debug.world");

    public static void fmlInit() {
    }
}
