/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.resources.Identifier;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

public class ModelHolderRegistry {
    public static final boolean DEBUG = BCDebugging.shouldDebugLog("lib.model.holder");

    static final List<ModelHolder> HOLDERS = new ArrayList<>();

    /** Re-(de)serializes every registered {@link ModelHolder}'s model definition, now that the atlas is ready
     * for the texture lookups some of them do while doing so (see e.g. {@code ModelHolderVariable#getModel()}).
     *
     * <p><b>Porting note:</b> 1.12's {@code TextureMap}/{@code TextureStitchEvent} sprite-*registration*
     * pipeline is gone, and the colour-blind-variant sprite wrapper this fed into ({@code AtlasSpriteVariants})
     * was already deleted this session in favour of the declarative {@code SpriteSource} system ({@code
     * BCColourBlindSpriteSource}, registered once globally via {@code RegisterSpriteSourcesEvent} rather than
     * per-holder) - so the {@code Set<Identifier>} each holder can add sprite locations into is never actually
     * read by anything any more.
     *
     * <p>That's only half of what this did, though: {@code ModelHolder#onTextureStitchPre(Set)} also
     * (re)loads each holder's own model definition from resources, which is very much still needed - {@code
     * ModelHolderVariable} (used by every BuildCraft variable model, e.g. {@code
     * buildcraft.factory.client.model.ModelHeatExchange}) was never getting its {@code rawModel} populated at
     * all before this was wired up, since nothing else called this. */
    public static void onTextureStitchPre() {
        Set<Identifier> unusedSpritesToRegister = new HashSet<>();
        for (ModelHolder holder : HOLDERS) {
            holder.onTextureStitchPre(unusedSpritesToRegister);
        }
    }

    public static void onModelBake() {
        for (ModelHolder holder : HOLDERS) {
            holder.onModelBake();
        }
        if (DEBUG) {
            BCLog.logger.info("[lib.model.holder] List of registered Models:");
            List<ModelHolder> holders = new ArrayList<>(HOLDERS);
            holders.sort(Comparator.comparing(a -> a.modelLocation.toString()));

            for (ModelHolder holder : holders) {
                String status = "  ";
                if (holder.failReason != null) {
                    status += "(" + holder.failReason + ")";
                } else if (!holder.hasBakedQuads()) {
                    status += "(Model was registered too late)";
                }

                BCLog.logger.info("  - {}{}", holder.modelLocation, status);
            }
            BCLog.logger.info("[lib.model.holder] Total of {} models", HOLDERS.size());
        }
    }
}
