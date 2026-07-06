/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Renders BuildCraft's blueprint/schematic 3D preview ({@link GuiSnapshotRenderState}) into its own off-screen
 * texture, which {@link net.minecraft.client.gui.render.pip.PictureInPictureRenderer} then blits into the GUI.
 * <p>
 * <b>Porting note:</b> replaces the old 1.12 approach of manually pushing GL viewport/scissor/perspective state and
 * drawing immediate-mode (see the removed {@code ClientSnapshots.renderSnapshot} body) - 1.21 renders
 * "3D content in a 2D GUI" by rendering into an isolated render target via this extension point (the same one
 * vanilla uses for {@code GuiEntityRenderer}/{@code GuiSignRenderer}). Blocks are tesselated directly via {@link
 * ModelBlockRenderer} (same primitive the chunk renderer itself uses); block entities go through {@link
 * BlockEntityRenderDispatcher} + {@link FeatureRenderDispatcher}, following the same submit-then-flush pattern
 * vanilla's {@code GuiEntityRenderer} uses for entities - this is the only vanilla precedent available for
 * rendering managed (block-)entity content inside a custom picture-in-picture callback, so the block-entity path
 * here is a best-effort extrapolation from that pattern rather than a directly-documented one; worth a visual
 * sanity check once in-game.
 * <p>
 * Live entities inside a snapshot are intentionally not rendered: schematics/blueprints don't actually capture
 * entities in practice, and the vanilla entity-submission API is shaped for a single centered subject (see
 * {@code GuiEntityRenderer}), not multiple entities positioned within a shared block scene. */
public class GuiSnapshotRenderer extends PictureInPictureRenderer<GuiSnapshotRenderState> {

    public GuiSnapshotRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<GuiSnapshotRenderState> getRenderStateClass() {
        return GuiSnapshotRenderState.class;
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void renderToTexture(GuiSnapshotRenderState renderState, PoseStack poseStack) {
        Snapshot snapshot = renderState.snapshot();
        FakeWorld world = renderState.world();

        int snapshotSize = Math.max(Math.max(snapshot.size.getX(), snapshot.size.getY()), snapshot.size.getZ());
        poseStack.translate(0, 0, -snapshotSize * 2F - 3);
        poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(20));
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees((System.currentTimeMillis() % 3600) / 10F));
        poseStack.translate(-snapshot.size.getX() / 2F, -snapshot.size.getY() / 2F, -snapshot.size.getZ() / 2F);
        poseStack.translate(0, snapshotSize * 0.1F, 0);

        Minecraft mc = Minecraft.getInstance();
        BlockStateModelSet blockStateModelSet = mc.getModelManager().getBlockStateModelSet();
        ModelBlockRenderer blockRenderer = new ModelBlockRenderer(true, false, mc.getBlockColors());
        BlockEntityRenderDispatcher blockEntityRenderDispatcher = mc.getBlockEntityRenderDispatcher();
        FeatureRenderDispatcher featureRenderDispatcher = mc.gameRenderer.getFeatureRenderDispatcher();
        CameraRenderState cameraRenderState = new CameraRenderState();
        boolean submittedAnyBlockEntity = false;

        for (int z = 0; z < snapshot.size.getZ(); z++) {
            for (int y = 0; y < snapshot.size.getY(); y++) {
                for (int x = 0; x < snapshot.size.getX(); x++) {
                    BlockPos pos = new BlockPos(x, y, z).offset(FakeWorld.BLUEPRINT_OFFSET);
                    BlockState blockState = world.getBlockState(pos);
                    if (!blockState.isAir()) {
                        BlockStateModel model = blockStateModelSet.get(blockState);
                        long seed = blockState.getSeed(pos);
                        BlockQuadOutput output = (qx, qy, qz, quad, instance) -> {
                            poseStack.pushPose();
                            poseStack.translate(qx, qy, qz);
                            var buffer = bufferSource.getBuffer(switch (quad.materialInfo().layer()) {
                                case SOLID -> RenderTypes.solidMovingBlock();
                                case CUTOUT -> RenderTypes.cutoutMovingBlock();
                                case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
                            });
                            buffer.putBakedQuad(poseStack.last(), quad, instance);
                            poseStack.popPose();
                        };
                        blockRenderer.tesselateBlock(
                            output, (float) (x - FakeWorld.BLUEPRINT_OFFSET.getX()),
                            (float) (y - FakeWorld.BLUEPRINT_OFFSET.getY()),
                            (float) (z - FakeWorld.BLUEPRINT_OFFSET.getZ()), world, pos, blockState, model, seed
                        );

                        BlockEntity blockEntity = world.getBlockEntity(pos);
                        if (blockEntity != null) {
                            BlockEntityRenderState state =
                                blockEntityRenderDispatcher.tryExtractRenderState(blockEntity, 1.0F, null);
                            if (state != null) {
                                poseStack.pushPose();
                                poseStack.translate(
                                    x - FakeWorld.BLUEPRINT_OFFSET.getX(), y - FakeWorld.BLUEPRINT_OFFSET.getY(),
                                    z - FakeWorld.BLUEPRINT_OFFSET.getZ()
                                );
                                blockEntityRenderDispatcher.submit(
                                    state, poseStack, featureRenderDispatcher.getSubmitNodeStorage(), cameraRenderState
                                );
                                poseStack.popPose();
                                submittedAnyBlockEntity = true;
                            }
                        }
                    }
                }
            }
        }

        if (submittedAnyBlockEntity) {
            featureRenderDispatcher.renderAllFeatures();
        }
    }

    @Override
    protected String getTextureLabel() {
        return "buildcraft_snapshot";
    }
}
