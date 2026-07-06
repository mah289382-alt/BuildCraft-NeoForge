/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public abstract class HudRenderer {
    protected abstract void renderImpl(Minecraft mc, LocalPlayer player, PoseStack poseStack);

    protected abstract boolean shouldRender(Minecraft mc, LocalPlayer player);

    protected void setupTransforms(PoseStack poseStack) {}

    public static void moveToHeldStack(Minecraft mc, int slot) {

    }

    public final void render(Minecraft mc, LocalPlayer player, PoseStack poseStack) {
        if (shouldRender(mc, player)) {
            poseStack.pushPose();
            setupTransforms(poseStack);
            renderImpl(mc, player, poseStack);
            poseStack.popPose();
        }
    }
}
