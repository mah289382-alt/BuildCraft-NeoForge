/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render.tile;

import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;


import buildcraft.lib.client.model.MutableVertex;

/** A variable sized element (like LED) that can render somewhere in a tile renderer. Passing a resolver instance
 * will let you modify the location, colour, lightmap, and size of the single element. This does not allow for
 * different textures.
 * <p>
 * <b>Porting note:</b> the original used {@code ModelLoader.White.INSTANCE} (a reserved 1.12 Forge atlas sprite
 * guaranteed to be a flat white pixel) so this could render a solid tinted colour while still going through the
 * normal lit block-atlas pipeline. There's no equivalent reserved sprite in MC 1.21's model system, so this is
 * rendered with {@link net.minecraft.client.renderer.rendertype.RenderTypes#debugQuads()} instead (a plain
 * untextured, unlit, translucent quad pipeline) - the caller is expected to provide a {@link VertexConsumer}
 * obtained from that render type. Texture/lightmap calls below become harmless no-ops against that format (see
 * {@link VertexConsumer#setUv(float, float)}), kept only so the colour/position API on {@link MutableVertex} stays
 * uniform with the rest of the renderer. A real white sprite now exists ({@code buildcraft.lib.BCLibSprites#WHITE},
 * see {@code buildcraft.lib.client.sprite.BCWhiteSpriteSource}), but switching this class to the textured/lit
 * pipeline would mean binding the block atlas and computing UVs here instead of relying on the render type to
 * ignore them - not worth it since {@code debugQuads()} already renders correctly and unlit is fine for the small
 * indicator cubes this draws. */

public class RenderPartCube {
    /** The centre of this element. */
    public final MutableVertex center = new MutableVertex();
    public double sizeX = 1 / 16.0, sizeY = 1 / 16.0, sizeZ = 1 / 16.0;

    /** Constructs a simple cube configured for a LED. */
    public RenderPartCube() {
        this(1 / 16.0, 1 / 16.0, 1 / 16.0);
    }

    public RenderPartCube(double x, double y, double z) {
        center.positiond(x, y, z);
    }

    /** Renders an element, without changing the vertex. However this does ignore the "normal" and "texture"
     * components of the vertex. */
    public void render(VertexConsumer vc) {
        render(vc, 0, 0, 0);
    }

    /** Same as {@link #render(VertexConsumer)}, but renders at {@link #center}'s position plus the given offset
     * (e.g. a camera-relative world offset) without mutating the stored centre - useful when a single shared
     * {@link RenderPartCube} instance (a fixed block-local position) is reused to render the same LED across many
     * different tiles/frames. */
    public void render(VertexConsumer vc, double offsetX, double offsetY, double offsetZ) {
        Vector3fc pos = center.positionvf();
        double x = pos.x() + offsetX;
        double y = pos.y() + offsetY;
        double z = pos.z() + offsetZ;

        double rX = sizeX / 2;
        double rY = sizeY / 2;
        double rZ = sizeZ / 2;

        vertex(vc, x - rX, y + rY, z + rZ);
        vertex(vc, x + rX, y + rY, z + rZ);
        vertex(vc, x + rX, y + rY, z - rZ);
        vertex(vc, x - rX, y + rY, z - rZ);

        vertex(vc, x - rX, y - rY, z - rZ);
        vertex(vc, x + rX, y - rY, z - rZ);
        vertex(vc, x + rX, y - rY, z + rZ);
        vertex(vc, x - rX, y - rY, z + rZ);

        vertex(vc, x - rX, y - rY, z + rZ);
        vertex(vc, x - rX, y + rY, z + rZ);
        vertex(vc, x - rX, y + rY, z - rZ);
        vertex(vc, x - rX, y - rY, z - rZ);

        vertex(vc, x + rX, y - rY, z - rZ);
        vertex(vc, x + rX, y + rY, z - rZ);
        vertex(vc, x + rX, y + rY, z + rZ);
        vertex(vc, x + rX, y - rY, z + rZ);

        vertex(vc, x - rX, y - rY, z - rZ);
        vertex(vc, x - rX, y + rY, z - rZ);
        vertex(vc, x + rX, y + rY, z - rZ);
        vertex(vc, x + rX, y - rY, z - rZ);

        vertex(vc, x + rX, y - rY, z + rZ);
        vertex(vc, x + rX, y + rY, z + rZ);
        vertex(vc, x - rX, y + rY, z + rZ);
        vertex(vc, x - rX, y - rY, z + rZ);
    }

    private void vertex(VertexConsumer vc, double x, double y, double z) {
        vc.addVertex((float) x, (float) y, (float) z)
            .setColor(center.colour_r & 0xFF, center.colour_g & 0xFF, center.colour_b & 0xFF, center.colour_a & 0xFF)
            .setUv(center.tex_u, center.tex_v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(center.light_sky << 4, center.light_block << 4);
    }
}
