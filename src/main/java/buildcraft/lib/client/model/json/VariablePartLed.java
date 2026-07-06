/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.model.json;

import com.google.gson.JsonObject;

import net.minecraft.core.Direction;

import buildcraft.lib.BCLibSprites;
import buildcraft.lib.client.model.json.JsonVariableModel.ITextureGetter;
import buildcraft.lib.expression.FunctionContext;

/** <b>Porting note:</b> the original used {@code ModelLoader.White.INSTANCE} (a reserved 1.12 Forge atlas sprite
 * guaranteed to be a flat white pixel) so LEDs could render a solid tinted colour while still going through the
 * normal lit block-atlas pipeline (the colour comes from {@link VariablePartCuboidBase#addQuads} tinting via
 * {@code quad.colouri(rgba)}, not from any real texture detail). There's no equivalent reserved sprite in MC
 * 1.21's model system - same gap already noted in {@code AddonDefaultRenderer}/{@code RenderPartCube}. This is
 * now backed by {@link BCLibSprites#WHITE}, a custom sprite registered via {@code BCWhiteSpriteSource}. */
public class VariablePartLed extends VariablePartCuboidBase {
    private static final VariableFaceData FACE_DATA = new VariableFaceData();

    static {
        FACE_DATA.uvs.minU = 1 / 16.0f;
        FACE_DATA.uvs.minV = 2 / 16.0f;
        FACE_DATA.uvs.maxU = 1 / 16.0f;
        FACE_DATA.uvs.maxV = 2 / 16.0f;
    }

    public VariablePartLed(JsonObject obj, FunctionContext fnCtx) {
        super(obj, fnCtx);
    }

    @Override
    protected VariableFaceData getFaceData(Direction side, ITextureGetter spriteLookup) {
        // Resolved lazily, not in the static initializer - the atlas isn't stitched yet at class-load time.
        FACE_DATA.sprite = BCLibSprites.WHITE.getSprite();
        FACE_DATA.uvs.minU = 1 / 16.0f;
        FACE_DATA.uvs.minV = 2 / 16.0f;
        FACE_DATA.uvs.maxU = 1 / 16.0f;
        FACE_DATA.uvs.maxV = 2 / 16.0f;
        return FACE_DATA;
    }
}
