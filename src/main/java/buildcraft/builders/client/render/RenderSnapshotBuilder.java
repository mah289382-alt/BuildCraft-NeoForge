/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import java.util.Collections;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;


import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.render.ItemRenderUtil;
import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.misc.VecUtil;

import buildcraft.builders.BCBuildersSprites;
import buildcraft.builders.snapshot.ITileForSnapshotBuilder;
import buildcraft.builders.snapshot.SnapshotBuilder;
import buildcraft.core.client.BuildCraftLaserManager;

/** <b>Porting note:</b> {@code poseStack} is the one handed to {@code BlockEntityRenderer.submit()} - the dispatcher
 * has already translated it to {@code (tilePos - cameraPos)}, so anything submitted through it (the floating items,
 * via {@link ItemRenderUtil}) only needs to be offset relative to {@code tilePos}, not the camera. {@code vc} on the
 * other hand is a raw, non-pose-aware {@link VertexConsumer} (the robot model and the lasers), which needs fully
 * camera-relative coordinates - the laser data keeps absolute world coordinates and lets
 * {@link LaserRenderer_BC8#renderLaserDynamic} (via {@code LaserCompiledBuffer}) subtract the camera position at
 * render time, while the robot's quads have the camera position subtracted here directly since they're rebuilt
 * fresh every frame anyway. */

public class RenderSnapshotBuilder {
    public static <T extends ITileForSnapshotBuilder> void render(
        SnapshotBuilder<T> snapshotBuilder,
        BlockPos tilePos,
        float partialTicks,
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        VertexConsumer vc
    ) {
        for (SnapshotBuilder<T>.PlaceTask placeTask : snapshotBuilder.clientPlaceTasks) {
            Vec3 prevPos = snapshotBuilder.prevClientPlaceTasks.stream()
                .filter(renderTaskLocal -> renderTaskLocal.pos.equals(placeTask.pos))
                .map(snapshotBuilder::getPlaceTaskItemPos)
                .findFirst()
                .orElse(snapshotBuilder.getPlaceTaskItemPos(snapshotBuilder.new PlaceTask(tilePos, Collections.emptyList(), 0L)));
            Vec3 pos = prevPos.add(snapshotBuilder.getPlaceTaskItemPos(placeTask).subtract(prevPos).scale(partialTicks));
            for (ItemStack item : placeTask.items) {
                ItemRenderUtil.renderItemStack(
                    poseStack,
                    submitNodeCollector,
                    pos.x - tilePos.getX(),
                    pos.y - tilePos.getY(),
                    pos.z - tilePos.getZ(),
                    item,
                    LaserRenderer_BC8.computeLightmap(pos.x, pos.y, pos.z, 0),
                    Direction.SOUTH
                );
            }
            ItemRenderUtil.endItemBatch();
        }

        Vec3 robotPos = snapshotBuilder.robotPos;
        if (robotPos != null) {
            if (snapshotBuilder.prevRobotPos != null) {
                robotPos = snapshotBuilder.prevRobotPos.add(robotPos.subtract(snapshotBuilder.prevRobotPos).scale(partialTicks));
            }

            Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();

            int i = 0;
            for (Direction face : Direction.values()) {
                ModelUtil.createFace(
                    face,
                    new Vector3f((float) robotPos.x, (float) robotPos.y, (float) robotPos.z),
                    new Vector3f(4 / 16F, 4 / 16F, 4 / 16F),
                    new ModelUtil.UvFaceData(
                        BCBuildersSprites.ROBOT.getInterpU((i * 8) / 64D),
                        BCBuildersSprites.ROBOT.getInterpV(0 / 64D),
                        BCBuildersSprites.ROBOT.getInterpU(((i + 1) * 8) / 64D),
                        BCBuildersSprites.ROBOT.getInterpV(8 / 64D)
                    )
                )
                    .translated(-camera.x, -camera.y, -camera.z)
                    .lighti(LaserRenderer_BC8.computeLightmap(robotPos.x, robotPos.y, robotPos.z, 0))
                    .render(vc);
                i++;
            }

            for (SnapshotBuilder.BreakTask breakTask : snapshotBuilder.clientBreakTasks) {
                LaserRenderer_BC8.renderLaserDynamic(
                    new LaserData_BC8(
                        BuildCraftLaserManager.POWERS[(int) Math.round(
                            MathUtil.clamp(
                                breakTask.power * 1D / breakTask.getTarget(),
                                0D,
                                1D
                            ) * (BuildCraftLaserManager.POWERS.length - 1)
                        )],
                        robotPos.subtract(new Vec3(0, 0.27, 0)),
                        new Vec3(breakTask.pos).add(VecUtil.VEC_HALF),
                        1 / 16D
                    ),
                    vc
                );
            }
        }
    }
}
