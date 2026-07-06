/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.debug;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.render.DetachedRenderer.IDetachedRenderer;


public enum DebugRenderHelper implements IDetachedRenderer {
    INSTANCE;

    @Override
    public void render(Player player, float partialTicks) {
        IAdvDebugTarget target = BCAdvDebugging.INSTANCE.targetClient;
        if (target == null) {
            return;
        } else if (!target.doesExistInWorld()) {
            // targetClient = null;
            // return;
        }
        IDetachedRenderer renderer = target.getDebugRenderer();
        if (renderer != null) {
            renderer.render(player, partialTicks);
        }
    }

    /** Renders the 6 faces of an axis-aligned box, in world space, using the given colour. Intended to be used with
     * a {@link VertexConsumer} obtained for {@link net.minecraft.client.renderer.rendertype.RenderTypes#debugQuads()}
     * or {@link net.minecraft.client.renderer.rendertype.RenderTypes#debugFilledBox()} (POSITION_COLOR, no culling,
     * translucent). */
    public static void renderAABB(VertexConsumer vc, AABB aabb, int colour) {
        renderAABB(vc, aabb, colour, 0, 0, 0);
    }

    /** Renders a small cuboid (a quarter-sized box centred in the block) at the given block position. */
    public static void renderSmallCuboid(VertexConsumer vc, BlockPos pos, int colour) {
        AABB box = new AABB(0.25, 0.25, 0.25, 0.75, 0.75, 0.75);
        renderAABB(vc, box, colour, pos.getX(), pos.getY(), pos.getZ());
    }

    private static void renderAABB(VertexConsumer vc, AABB aabb, int colour, double ox, double oy, double oz) {
        int r = colour & 0xFF;
        int g = (colour >> 8) & 0xFF;
        int b = (colour >> 16) & 0xFF;
        int a = (colour >>> 24) & 0xFF;

        // vc.addVertex(x, y, z) (the non-pose-aware overload) expects camera-relative coordinates, not absolute
        // world coordinates - this used to be handled by a GL11.glTranslated camera offset applied by the caller.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        ox -= camera.x;
        oy -= camera.y;
        oz -= camera.z;

        double x0 = ox + aabb.minX, x1 = ox + aabb.maxX;
        double y0 = oy + aabb.minY, y1 = oy + aabb.maxY;
        double z0 = oz + aabb.minZ, z1 = oz + aabb.maxZ;

        // DOWN
        quad(vc, r, g, b, a, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        // UP
        quad(vc, r, g, b, a, x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1);
        // NORTH
        quad(vc, r, g, b, a, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        // SOUTH
        quad(vc, r, g, b, a, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        // WEST
        quad(vc, r, g, b, a, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
        // EAST
        quad(vc, r, g, b, a, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void quad(
        VertexConsumer vc, int r, int g, int b, int a,
        double x0, double y0, double z0,
        double x1, double y1, double z1,
        double x2, double y2, double z2,
        double x3, double y3, double z3
    ) {
        vc.addVertex((float) x0, (float) y0, (float) z0).setColor(r, g, b, a);
        vc.addVertex((float) x1, (float) y1, (float) z1).setColor(r, g, b, a);
        vc.addVertex((float) x2, (float) y2, (float) z2).setColor(r, g, b, a);
        vc.addVertex((float) x3, (float) y3, (float) z3).setColor(r, g, b, a);
    }
}
