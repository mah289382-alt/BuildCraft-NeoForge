/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.model;

import java.util.List;

import com.google.common.collect.ImmutableList;

import net.minecraft.client.resources.model.geometry.BakedQuad;

/** Porting note: 1.12's {@code IBakedModel} (sprite/face-occlusion/particle-texture/transforms/overrides all
 * bundled into one interface) is gone — item rendering moved to {@link buildcraft.lib.client.model.ModelItemSimple
 * ModelItemSimple} (implementing the modern {@code ItemModel} interface). This class is now just a thin
 * varargs-array-flattening constructor adapter over it, since every existing call site passes
 * {@code MutableQuad[]...} (e.g. {@code STATIC.getCutoutQuads(), DYNAMIC.getCutoutQuads()}) rather than a single
 * flat list. */
public class ModelPluggableItem extends ModelItemSimple {
    public ModelPluggableItem(MutableQuad[]... quads) {
        super(flatten(quads), TRANSFORM_PLUG_AS_ITEM, false);
    }

    private static List<BakedQuad> flatten(MutableQuad[]... quads) {
        ImmutableList.Builder<BakedQuad> list = ImmutableList.builder();
        for (MutableQuad[] qa : quads) {
            for (MutableQuad q : qa) {
                list.add(q.toBakedItem());
            }
        }
        return list.build();
    }
}
