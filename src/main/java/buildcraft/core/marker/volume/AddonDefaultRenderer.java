/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.core.marker.volume;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import buildcraft.lib.BCLibSprites;
import buildcraft.lib.client.sprite.BCWhiteSpriteSource;

/** <b>Porting note:</b> {@code net.minecraft.client.renderer.BufferBuilder} -> {@code com.mojang.blaze3d.vertex.BufferBuilder},
 * {@code Player} -> {@code Player}, {@code AABB} -> {@code AABB}. The old {@code .pos(...).color(...)
 * .tex(...).lightmap(...).endVertex()} chain is replaced by {@code .addVertex(x, y, z).setColor(...).setUv(...)
 * .setLight(...)} (each {@code addVertex} call implicitly finishes the previous vertex).
 *
 * <p>{@code ModelLoader.White.INSTANCE} (a 1x1 white sprite) no longer exists in this MC version - the no-arg
 * constructor now uses {@link BCLibSprites#WHITE}, a custom sprite registered via {@link BCWhiteSpriteSource}. */
public class AddonDefaultRenderer<T extends Addon> implements IFastAddonRenderer<T> {
    private final TextureAtlasSprite s;

    public AddonDefaultRenderer() {
        this(BCLibSprites.WHITE.getSprite());
    }

    public AddonDefaultRenderer(TextureAtlasSprite s) {
        this.s = s;
    }

    @Override
    public void renderAddonFast(T addon, Player player, float partialTicks, VertexConsumer builder) {
        AABB bb = addon.getBoundingBox();

        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(204, 204, 204, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(204, 204, 204, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(204, 204, 204, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(204, 204, 204, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);

        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(204, 204, 204, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(204, 204, 204, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(204, 204, 204, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(204, 204, 204, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);

        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(127, 127, 127, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(127, 127, 127, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(127, 127, 127, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(127, 127, 127, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);

        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(255, 255, 255, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(255, 255, 255, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(255, 255, 255, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(255, 255, 255, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);

        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.maxZ).setColor(153, 153, 153, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.maxZ).setColor(153, 153, 153, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.maxY, (float) bb.minZ).setColor(153, 153, 153, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.minX, (float) bb.minY, (float) bb.minZ).setColor(153, 153, 153, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);

        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.minZ).setColor(153, 153, 153, 255).setUv(s.getU0(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.minZ).setColor(153, 153, 153, 255).setUv(s.getU0(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).setColor(153, 153, 153, 255).setUv(s.getU1(), s.getV1()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
        builder.addVertex((float) bb.maxX, (float) bb.minY, (float) bb.maxZ).setColor(153, 153, 153, 255).setUv(s.getU1(), s.getV0()).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(240).setNormal(0, 1, 0);
    }
}
