/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.robotics.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.misc.WorldUtil;

import buildcraft.core.BCCoreItems;
import buildcraft.core.item.ItemPaintbrush_BC8;
import buildcraft.robotics.container.ContainerZonePlanner;
import buildcraft.robotics.zone.ZonePlan;
import buildcraft.robotics.zone.ZonePlannerMapChunk;
import buildcraft.robotics.zone.ZonePlannerMapChunk.MapColourData;
import buildcraft.robotics.zone.ZonePlannerMapChunkKey;
import buildcraft.robotics.zone.ZonePlannerMapDataClient;

public class GuiZonePlanner extends GuiBC8<ContainerZonePlanner> {
    private static final Identifier TEXTURE_BASE = Identifier.parse("buildcraftrobotics:textures/gui/zone_planner.png");
    private static final int SIZE_X = 256, SIZE_Y = 228;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);
    private static final GuiIcon ICON_PROGRESS_INPUT = new GuiIcon(TEXTURE_BASE, 9, 228, 28, 9);
    private static final GuiIcon ICON_PROGRESS_OUTPUT = new GuiIcon(TEXTURE_BASE, 0, 228, 9, 28);
    private static final GuiRectangle RECT_PROGRESS_INPUT = new GuiRectangle(44, 128, 28, 9);
    private static final GuiRectangle RECT_PROGRESS_OUTPUT = new GuiRectangle(236, 45, 9, 28);
    private float startMouseX = 0;
    private float startMouseY = 0;
    private float startPositionX = 0;
    private float startPositionZ = 0;
    private float camY = 256;
    private float scaleSpeed = 0;
    private float positionX;
    private float positionZ;
    private boolean canDrag = false;
    private BlockPos lastSelected = null;
    private BlockPos selectionStartXZ = null;
    private ZonePlan bufferLayer = null;

    public GuiZonePlanner(ContainerZonePlanner container) {
        super(container);
        BlockPos tilePos = container.tile.getBlockPos();
        positionX = tilePos.getX();
        positionZ = tilePos.getZ();
    }

    private ItemStack getCurrentStack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return ItemStack.EMPTY;
        return mc.player.containerMenu.getCarried();
    }

    private ItemStack getPaintbrush() {
        ItemStack currentStack = getCurrentStack();
        if (!currentStack.isEmpty() && currentStack.getItem() instanceof ItemPaintbrush_BC8) {
            return currentStack;
        }
        return null;
    }

    private ItemPaintbrush_BC8.Brush getPaintbrushBrush() {
        ItemStack paintbrush = getPaintbrush();
        if (paintbrush != null) {
            ItemPaintbrush_BC8.Brush brush = BCCoreItems.paintbrush.get().getBrushFromStack(paintbrush);
            if (brush.colour != null) {
                return brush;
            }
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // scrollY is in notches; old wheel value was ~120/notch, divided by 30 → 4 per notch
        scaleSpeed -= (float) scrollY * 4F;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        super.mouseClicked(event, doubleClick);
        canDrag = false;
        if (getPaintbrush() != null) {
            if (lastSelected != null) {
                selectionStartXZ = lastSelected;
            }
        } else if (getCurrentStack().isEmpty()) {
            startPositionX = positionX;
            startPositionZ = positionZ;
            startMouseX = (float) event.x();
            startMouseY = (float) event.y();
            canDrag = true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        super.mouseDragged(event, dx, dy);
        int mouseX = (int) event.x();
        int mouseY = (int) event.y();
        int clickedMouseButton = event.button();
        if (!canDrag) {
            if (lastSelected != null && getPaintbrushBrush() != null) {
                bufferLayer = new ZonePlan(container.tile.layers[getPaintbrushBrush().colour.getId()]);
                if (selectionStartXZ != null && getPaintbrushBrush() != null && lastSelected != null) {
                    for (int x = Math.min(selectionStartXZ.getX(), lastSelected.getX());
                         x < Math.max(selectionStartXZ.getX(), lastSelected.getX());
                         x++) {
                        for (int z = Math.min(selectionStartXZ.getZ(), lastSelected.getZ());
                             z < Math.max(selectionStartXZ.getZ(), lastSelected.getZ());
                             z++) {
                            if (clickedMouseButton == 0) {
                                bufferLayer.set(
                                    x - container.tile.getBlockPos().getX(),
                                    z - container.tile.getBlockPos().getZ(),
                                    true
                                );
                            } else if (clickedMouseButton == 1) {
                                bufferLayer.set(
                                    x - container.tile.getBlockPos().getX(),
                                    z - container.tile.getBlockPos().getZ(),
                                    false
                                );
                            }
                        }
                    }
                }
            }
            return true;
        }
        float deltaX = mouseX - startMouseX;
        float deltaY = mouseY - startMouseY;
        float s = 0.3F;
        positionX = startPositionX - deltaX * s;
        positionZ = startPositionZ - deltaY * s;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        super.mouseReleased(event);
        selectionStartXZ = null;
        if (getPaintbrushBrush() != null && bufferLayer != null) {
            container.tile.layers[getPaintbrushBrush().colour.getId()] = bufferLayer;
            container.tile.sendLayerToServer(getPaintbrushBrush().colour.getId());
        }
        bufferLayer = null;
        return true;
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        // Porting note: GuiIcon#drawAt now needs the GuiGraphicsExtractor and takes an (x, y) pair, not an
        // IGuiArea directly.
        ICON_GUI.drawAt(graphics, mainGui.rootElement.getX(), mainGui.rootElement.getY());

        drawProgress(
            RECT_PROGRESS_INPUT,
            ICON_PROGRESS_INPUT,
            container.tile.deltaProgressInput.getDynamic(partialTicks),
            1
        );
        drawProgress(
            RECT_PROGRESS_OUTPUT,
            ICON_PROGRESS_OUTPUT,
            1,
            container.tile.deltaProgressOutput.getDynamic(partialTicks)
        );
    }

    /** Always returns null - ray-tracing into the 3D viewport requires GLU (unavailable in LWJGL 3). Its only
     * two callers (mouse-selection logic in the original 1.12 source) were already stripped out along with the
     * rest of the 3D viewport's rendering (see {@link #drawForegroundLayer}'s own TODO) - kept as an honest stub
     * documenting the gap rather than removed, since the same JOML-based reimplementation that revives the
     * viewport will need this too.
     * TODO: reimplement using JOML matrix inversion once the 3D viewport is ported to PoseStack/RenderSystem. */
    private BlockPos rayTrace(int unusedScreenX, int unusedScreenY) {
        return null;
    }

    @Override
    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {
        camY += scaleSpeed;
        scaleSpeed *= 0.7F;
        int posX = (int) positionX;
        int posZ = (int) positionZ;
        Level clientLevel = Minecraft.getInstance().level;
        int dimension = clientLevel != null ? WorldUtil.getDimensionId(clientLevel) : 0;
        {
            ChunkPos chunkPos = new ChunkPos(posX >> 4, posZ >> 4);
            ZonePlannerMapChunk zonePlannerMapChunk = clientLevel == null ? null
                : ZonePlannerMapDataClient.INSTANCE.getChunk(
                    clientLevel,
                    new ZonePlannerMapChunkKey(chunkPos, dimension, container.tile.getZonePlannerLevel())
                );
            BlockPos pos = null;
            if (zonePlannerMapChunk != null) {
                MapColourData data = zonePlannerMapChunk.getData(posX, posZ);
                if (data != null) {
                    pos = new BlockPos(posX, data.posY(), posZ);
                }
            }
            if (pos != null && pos.getY() + 10 > camY) {
                camY = Math.max(camY, pos.getY() + 10);
            }
        }

        if (lastSelected != null) {
            String text = "X: " + lastSelected.getX() + " Y: " + lastSelected.getY() + " Z: " + lastSelected.getZ();
            graphics.text(font, text, leftPos + 130, topPos + 130, 0x404040, false);
        }

        // TODO: 3D map viewport not ported. The original rendered a perspective 3D view using:
        // GL matrix stack (matrixMode/pushMatrix/popMatrix/loadIdentity/scale/rotate/translate),
        // GLU.gluPerspective + GLU.gluUnProject (LWJGL 3 has no GLU), javax.vecmath.Vector3d
        // (not on classpath), GlStateManager.viewport/callList, and LWJGL Mouse position.
        // Needs full rewrite using JOML ray-picking when 3D viewport is re-implemented.
        lastSelected = null;
    }
}
