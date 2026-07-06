/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import java.util.List;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;


import buildcraft.api.core.render.ISprite;
import buildcraft.api.transport.pipe.IPipeFlowRenderer;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.render.ItemRenderUtil;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.misc.ColourUtil;

import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.pipe.flow.PipeFlowItems;
import buildcraft.transport.pipe.flow.TravellingItem;

/** <b>Porting note:</b> mirrors {@link IPipeFlowRenderer}'s class javadoc. {@code javax.vecmath.{Point3f,
 * Tuple3f,Vector3f}} -&gt; plain {@code org.joml.Vector3f} (same fix as {@code ModelPipeItem}/{@code
 * PipeBaseModelGenStandard}). Travelling-item rendering genuinely needs the real {@code poseStack}/{@code
 * submitNodeCollector} passed down from {@code submit} - {@code ItemRenderUtil#renderItemStack} now works
 * through {@code ItemStackRenderState#submit} (confirmed via its own already-ported source), which only makes
 * sense against the current frame's actual submit-node collector, unlike the coloured-box quads below it (raw
 * geometry, drawn the same {@code MultiBufferSource.BufferSource}-pulled-from-{@code Minecraft.getInstance()
 * .renderBuffers()} way as {@code PipeFlowRendererFluids}). {@code BufferBuilder#setTranslation}/{@code
 * .render(BufferBuilder)} -&gt; {@code MutableQuad#translated(...)}/{@code .render(VertexConsumer)} (the
 * coloured-box quads are built once in local 0..1-cube space in {@link #onModelBake}, then translated to the
 * item's camera-relative position per draw instead of relying on buffer-translation state). */

public enum PipeFlowRendererItems implements IPipeFlowRenderer<PipeFlowItems> {
    INSTANCE;

    private static final MutableQuad[] COLOURED_QUADS = new MutableQuad[6];

    public static void onModelBake() {
        Vector3f center = new Vector3f();
        Vector3f radius = new Vector3f(0.2f, 0.2f, 0.2f);

        ISprite sprite = BCTransportSprites.COLOUR_ITEM_BOX;
        UvFaceData uvs = new UvFaceData();
        uvs.minU = (float) sprite.getInterpU(0);
        uvs.maxU = (float) sprite.getInterpU(1);
        uvs.minV = (float) sprite.getInterpV(0);
        uvs.maxV = (float) sprite.getInterpV(1);

        for (Direction face : Direction.values()) {
            MutableQuad q = ModelUtil.createFace(face, center, radius, uvs);
            q.setCalculatedDiffuse();
            COLOURED_QUADS[face.ordinal()] = q;
        }
    }

    @Override
    public void render(PipeFlowItems flow, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector) {
        Level world = flow.pipe.getHolder().getPipeWorld();
        long now = world.getGameTime();
        BlockPos pipePos = flow.pipe.getHolder().getPipePos();
        int lightc = LaserRenderer_BC8.computeLightmap(pipePos.getX() + 0.5, pipePos.getY() + 0.5, pipePos.getZ() + 0.5, 0);

        List<TravellingItem> toRender = flow.getAllItemsForRender();

        MultiBufferSource.BufferSource bufferSource = null;
        RenderType colourRenderType = null;
        VertexConsumer colourBuffer = null;

        for (TravellingItem item : toRender) {
            Vec3 pos = item.getRenderPosition(BlockPos.ZERO, now, partialTicks, flow);

            ItemStack stack = item.clientItemLink.get();
            if (stack != null && !stack.isEmpty()) {
                ItemRenderUtil.renderItemStack(poseStack, submitNodeCollector, x + pos.x, y + pos.y, z + pos.z,
                    stack, item.stackSize, lightc, item.getRenderDirection(now, partialTicks));
            }
            if (item.colour != null) {
                if (bufferSource == null) {
                    bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
                    colourRenderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
                    colourBuffer = bufferSource.getBuffer(colourRenderType);
                }
                int col = ColourUtil.getLightHex(item.colour);
                int r = (col >> 16) & 0xFF;
                int g = (col >> 8) & 0xFF;
                int b = col & 0xFF;
                for (MutableQuad q : COLOURED_QUADS) {
                    MutableQuad q2 = new MutableQuad(q);
                    q2.translated(x + pos.x, y + pos.y, z + pos.z);
                    q2.lighti(lightc);
                    q2.multColouri(r, g, b, 255);
                    q2.render(colourBuffer);
                }
            }
        }

        if (bufferSource != null) {
            bufferSource.endBatch(colourRenderType);
        }
    }
}
