/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.client.render;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


import buildcraft.api.mj.MjAPI;
import buildcraft.api.transport.pipe.IPipeFlowRenderer;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.misc.VecUtil;

import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.pipe.flow.PipeFlowPower;
import buildcraft.transport.pipe.flow.PipeFlowPower.Section;

/** <b>Porting note:</b> mirrors {@link IPipeFlowRenderer}'s/{@code PipeFlowRendererFluids}'s class javadocs -
 * raw-quad geometry, so the passed {@code poseStack}/{@code submitNodeCollector} are ignored in favour of a
 * {@code MultiBufferSource.BufferSource} pulled from {@code Minecraft.getInstance().renderBuffers()}.
 * {@code javax.vecmath.Point3f} -&gt; plain {@code org.joml.Vector3f}. {@code BufferBuilder#setTranslation(x, y,
 * z)} (pushed once for the whole pipe, then reset to {@code (0,0,0)} at the end) -&gt; each quad is translated
 * individually via {@code MutableQuad#translated(x, y, z)} right before {@code render(VertexConsumer)}, since
 * there's no longer a single mutable buffer-wide translation to push/pop. */

public enum PipeFlowRendererPower implements IPipeFlowRenderer<PipeFlowPower> {
    INSTANCE;

    @Override
    public void render(PipeFlowPower flow, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector) {
        double centrePower = 0;
        double[] power = new double[6];
        for (Direction side : Direction.values()) {
            Section s = flow.getSection(side);
            int i = side.ordinal();
            power[i] = s.displayPower / (double) MjAPI.MJ;
            centrePower = Math.max(centrePower, power[i]);
        }

        if (centrePower <= 0) {
            return;
        }

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType renderType = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer buffer = bufferSource.getBuffer(renderType);

        for (Direction side : Direction.values()) {
            if (!flow.pipe.isConnected(side)) {
                continue;
            }
            int i = side.ordinal();
            Section s = flow.getSection(side);
            double offset = computeOffset(s.clientDisplayFlowLast, s.clientDisplayFlow, partialTicks);
            renderSidePower(side, power[i], centrePower, offset, x, y, z, buffer);
        }

        Vec3 offsetLast = flow.clientDisplayFlowCentreLast;
        Vec3 offsetThis = flow.clientDisplayFlowCentre;
        double offsetX = computeOffset(offsetLast.x, offsetThis.x, partialTicks);
        double offsetY = computeOffset(offsetLast.y, offsetThis.y, partialTicks);
        double offsetZ = computeOffset(offsetLast.z, offsetThis.z, partialTicks);

        renderCentrePower(centrePower, offsetX, offsetY, offsetZ, x, y, z, buffer);

        bufferSource.endBatch(renderType);
    }

    private static double computeOffset(double tick0, double tick1, float partialTicks) {
        if (tick0 + 8 < tick1) {
            // overflow upwards
            tick0 += 16;
        } else if (tick1 + 8 < tick0) {
            // overflow downwards
            tick1 += 16;
        }
        double offset = MathUtil.interp(partialTicks, tick0, tick1);
        if (offset >= 16) {
            offset -= 16;
        }
        return offset;
    }

    private static void renderSidePower(Direction side, double power, double centrePower, double offset, double x,
        double y, double z, VertexConsumer bb) {
        if (power < 0) {
            return;
        }
        boolean overload = false;
        double radius = 0.248 * power;
        if (radius >= 0.248) {
            // overload = true;
            radius = 0.248;
        }

        TextureAtlasSprite sprite = (overload ? BCTransportSprites.POWER_FLOW_OVERLOAD : BCTransportSprites.POWER_FLOW)
            .getSprite();

        double centreRadius = 0.252 - (0.248 * centrePower);

        Vec3 centre = VecUtil.offset(VecUtil.VEC_HALF, side, 0.25 + 0.125 - centreRadius / 2);
        Vec3 radiusV = new Vec3(radius, radius, radius);
        radiusV = VecUtil.replaceValue(radiusV, side.getAxis(), 0.125 + centreRadius / 2);

        Vector3f centreF = new Vector3f((float) centre.x, (float) centre.y, (float) centre.z);
        Vector3f radiusF = new Vector3f((float) radiusV.x, (float) radiusV.y, (float) radiusV.z);

        UvFaceData uvs = new UvFaceData();
        for (Direction face : Direction.values()) {
            if (face == side.getOpposite()) {
                continue;
            }

            AABB box = new AABB(centre.subtract(radiusV).scale(0.5), centre.add(radiusV).scale(0.5));
            box = box.move(VecUtil.offset(Vec3.ZERO, side, offset * side.getAxisDirection().getStep() / 32));
            ModelUtil.mapBoxToUvs(box, face, uvs);

            MutableQuad quad = ModelUtil.createFace(face, centreF, radiusF, uvs);
            quad.texFromSprite(sprite);
            quad.lighti(15, 15);
            quad.translated(x, y, z);
            quad.render(bb);
        }
    }

    private static void renderCentrePower(double power, double offsetX, double offsetY, double offsetZ, double x,
        double y, double z, VertexConsumer bb) {
        boolean overload = false;
        float radius = 0.248f * (float) power;
        if (radius > 0.248f) {
            // overload = true;
            radius = 0.248f;
        }
        TextureAtlasSprite sprite = (overload ? BCTransportSprites.POWER_FLOW_OVERLOAD : BCTransportSprites.POWER_FLOW)
            .getSprite();

        Vector3f centre = new Vector3f(0.5f, 0.5f, 0.5f);
        Vector3f radiusP = new Vector3f(radius, radius, radius);

        UvFaceData uvs = new UvFaceData();

        for (Direction face : Direction.values()) {

            AABB box = new AABB(
                new Vec3(0.5 - radius, 0.5 - radius, 0.5 - radius).scale(0.5), //
                new Vec3(0.5 + radius, 0.5 + radius, 0.5 + radius).scale(0.5)//
            );
            box = box.move(offsetX / 32.0, offsetY / 32.0, offsetZ / 32.0);
            ModelUtil.mapBoxToUvs(box, face, uvs);

            MutableQuad quad = ModelUtil.createFace(face, centre, radiusP, uvs);
            quad.texFromSprite(sprite);
            quad.lighti(15, 15);
            quad.translated(x, y, z);
            quad.render(bb);
        }
    }
}
