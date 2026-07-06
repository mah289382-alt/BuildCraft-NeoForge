/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;


import buildcraft.lib.BCLibConfig;

/** <b>Porting note:</b> MC 1.21 replaced the old "extract raw {@code BakedQuad}s and hand-draw them with a custom
 * {@code BufferBuilder}" approach with a fully declarative one: {@link Minecraft#getItemModelResolver()} bakes an
 * {@link ItemStackRenderState} for a stack once, and that state's {@link ItemStackRenderState#submit} submits
 * everything (including enchantment glint and any special/built-in models) into a {@link SubmitNodeCollector}. This
 * also means the old GL-display-list fallback path for "complex" items (glowing/special-rendered items) is no
 * longer needed - {@code submit()} already handles every case uniformly. */

public class ItemRenderUtil {

    private static final Random modelOffsetRandom = new Random(0);

    /** Used to render a lot of items in sequential order. */
    public static void renderItemStack(
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector, double x, double y, double z, ItemStack stack,
        int lightCoords, Direction dir
    ) {
        renderItemStack(poseStack, submitNodeCollector, x, y, z, stack, stack.getCount(), lightCoords, dir);
    }

    /** Used to render a lot of items in sequential order. */
    public static void renderItemStack(
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector, double x, double y, double z, ItemStack stack,
        int stackCount, int lightCoords, Direction dir
    ) {
        if (stack.isEmpty()) {
            return;
        }
        try {
            renderItemStackInternal(poseStack, submitNodeCollector, x, y, z, stack, stackCount, lightCoords, dir);
        } catch (Throwable t) {
            throw new RuntimeException("Exception rendering item stack " + stack, t);
        }
    }

    private static void renderItemStackInternal(
        PoseStack poseStack, SubmitNodeCollector submitNodeCollector, double x, double y, double z, ItemStack stack,
        int stackCount, int lightCoords, Direction dir
    ) {
        if (dir == null) {
            dir = Direction.EAST;
        }
        dir = BCLibConfig.rotateTravelingItems.changeFacing(dir);

        Minecraft mc = Minecraft.getInstance();
        ItemStackRenderState renderState = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(renderState, stack, ItemDisplayContext.GROUND, mc.level, null, 0);

        final int itemModelCount = getStackModelCount(stackCount);

        if (itemModelCount > 1) {
            setupModelOffsetRandom(stack);
        }

        for (int i = 0; i < itemModelCount; i++) {
            poseStack.pushPose();

            if (i == 0) {
                poseStack.translate(x, y, z);
            } else {
                float dx = (modelOffsetRandom.nextFloat() * 2.0F - 1.0F) * 0.08F;
                float dy = (modelOffsetRandom.nextFloat() * 2.0F - 1.0F) * 0.08F;
                float dz = (modelOffsetRandom.nextFloat() * 2.0F - 1.0F) * 0.08F;
                poseStack.translate(x + dx, y + dy, z + dz);
            }

            float scale = 0.30f;
            poseStack.scale(scale, scale, scale);
            applyDirectionRotation(poseStack, Direction.SOUTH, dir);

            renderState.submit(poseStack, submitNodeCollector, lightCoords, OverlayTexture.NO_OVERLAY, -1);

            poseStack.popPose();
        }
    }

    /** Rotates the pose stack the same way {@code MutableQuad.rotate(Direction, Direction, ...)} used to rotate
     * individual quads - only here it's applied once to the whole item model via the pose stack. */
    private static void applyDirectionRotation(PoseStack poseStack, Direction from, Direction to) {
        if (from == to) {
            return;
        }
        // @formatter:off
        switch (from.getAxis()) {
            case X: {
                int mult = from.getStepX();
                switch (to.getAxis()) {
                    case X: poseStack.mulPose(Axis.YP.rotationDegrees(180)); break;
                    case Y: poseStack.mulPose(Axis.ZP.rotationDegrees(90 * mult * to.getStepY())); break;
                    case Z: poseStack.mulPose(Axis.YP.rotationDegrees(90 * mult * to.getStepZ())); break;
                }
                break;
            }
            case Y: {
                int mult = from.getStepY();
                switch (to.getAxis()) {
                    case X: poseStack.mulPose(Axis.ZP.rotationDegrees(-90 * mult * to.getStepX())); break;
                    case Y: poseStack.mulPose(Axis.ZP.rotationDegrees(180)); break;
                    case Z: poseStack.mulPose(Axis.XP.rotationDegrees(90 * mult * to.getStepZ())); break;
                }
                break;
            }
            case Z: {
                int mult = -from.getStepZ();
                switch (to.getAxis()) {
                    case X: poseStack.mulPose(Axis.YP.rotationDegrees(90 * mult * to.getStepX())); break;
                    case Y: poseStack.mulPose(Axis.XP.rotationDegrees(90 * mult * to.getStepY())); break;
                    case Z: poseStack.mulPose(Axis.YP.rotationDegrees(180)); break;
                }
                break;
            }
        }
        // @formatter:on
    }

    private static void setupModelOffsetRandom(ItemStack stack) {
        final long seed;
        if (stack.isEmpty()) {
            seed = 137;
        } else {
            Identifier regName = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (regName == null) {
                seed = 127;
            } else {
                int regNameSeed = regName.getNamespace().hashCode() ^ regName.getPath().hashCode();
                seed = regNameSeed & 0x7F_FF_FF_FF;
            }
        }
        modelOffsetRandom.setSeed(seed);
    }

    private static int getStackModelCount(int stackCount) {
        if (stackCount > 1) {
            if (stackCount > 16) {
                if (stackCount > 32) {
                    if (stackCount > 48) {
                        return 5;
                    } else {
                        return 4;
                    }
                } else {
                    return 3;
                }
            } else {
                return 2;
            }
        } else {
            return 1;
        }
    }

    /** No-op: kept for call-site compatibility. The old GL-matrix batching this guarded is no longer required - each
     * {@link PoseStack#pushPose()}/{@link PoseStack#popPose()} pair in {@link #renderItemStackInternal} is already
     * self-contained, and there's no longer a separate GL matrix stack to manage outside of it. */
    public static void endItemBatch() {
        // Intentionally empty.
    }
}
