/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import buildcraft.lib.client.render.HudRenderer;

public class HudSingleSchematic extends HudRenderer {
    @Override
    protected void renderImpl(Minecraft mc, LocalPlayer player, PoseStack poseStack) {

    }

    @Override
    protected boolean shouldRender(Minecraft mc, LocalPlayer player) {
        return false;
    }
}
