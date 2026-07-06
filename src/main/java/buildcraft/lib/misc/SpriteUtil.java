/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import javax.annotation.Nullable;

import com.mojang.authlib.GameProfile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import buildcraft.api.core.render.ISprite;

import buildcraft.lib.BCLibSprites;
import buildcraft.lib.client.sprite.SpriteRaw;

public class SpriteUtil {

    /** <b>Porting note:</b> in 1.21 there is no manual "bind this texture now, then draw immediate-mode" step any
     * more - {@link net.minecraft.client.renderer.rendertype.RenderType} declares its texture and the pipeline
     * binds it automatically when something is submitted through it. This is kept as a no-op purely so existing
     * {@link ISprite#bindTexture()} implementations (used by the not-yet-ported 2D GUI icon/sprite classes, which
     * still need their own pass to move to {@code GuiGraphics}-based drawing) continue to compile. Nothing in the
     * 3D in-world renderers calls this any more - they all pick a {@code RenderType} up front instead. */
    public static void bindBlockTextureMap() {
        // Intentionally empty - see porting note above.
    }

    /** @deprecated see the porting note on {@link #bindBlockTextureMap()}. */
    @Deprecated
    public static void bindTexture(String identifier) {
        // Intentionally empty - see porting note above.
    }

    /** @deprecated see the porting note on {@link #bindBlockTextureMap()}. */
    @Deprecated
    public static void bindTexture(Identifier identifier) {
        // Intentionally empty - see porting note above.
    }

    /** Transforms the given {@link Identifier}, adding ".png" to the end and prepending that
     * {@link Identifier#getPath()} with "textures/", just like what the old {@code TextureMap} did. */
    public static Identifier transformLocation(Identifier location) {
        return Identifier.fromNamespaceAndPath(location.getNamespace(), "textures/" + location.getPath() + ".png");
    }

    /** <b>Porting note:</b> the 1.12 skin-fetching API ({@code SkinManager.loadSkinFromCache}/{@code loadSkin}) was
     * synchronous, returning a "loading" placeholder location until the real skin resolved. 1.21's
     * {@link SkinManager} is fully async ({@code CompletableFuture}-based) - {@link SkinManager#createLookup} is
     * the modern equivalent of that same "return a placeholder now, resolve to the real skin later" pattern, so
     * this calls that and reads whatever it currently has. */
    @Nullable
    private static Identifier getSkinSpriteLocation0(GameProfile profile) {
        if (profile == null) {
            return null;
        }
        PlayerSkin skin = Minecraft.getInstance().getSkinManager().createLookup(profile, false).get();
        return skin == null ? null : skin.body().texturePath();
    }

    public static ISprite getFaceSprite(GameProfile profile) {
        if (profile == null) {
            return BCLibSprites.HELP;
        }
        Identifier loc = getSkinSpriteLocation0(profile);
        if (loc == null) {
            return BCLibSprites.LOCK;
        }
        return new SpriteRaw(loc, 8, 8, 8, 8, 64);
    }

    @Nullable
    public static ISprite getFaceOverlaySprite(GameProfile profile) {
        if (profile == null) {
            return null;
        }
        Identifier loc = getSkinSpriteLocation0(profile);
        if (loc == null) {
            return null;
        }
        return new SpriteRaw(loc, 40, 8, 8, 8, 64);
    }

    public static TextureAtlasSprite missingSprite() {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).missingSprite();
    }
}
