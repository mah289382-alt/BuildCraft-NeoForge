/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.misc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.mojang.blaze3d.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.ChatFormatting;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.guide.font.IFontRenderer;
import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.sprite.SpriteNineSliced;
import buildcraft.lib.client.sprite.SubSprite;
import buildcraft.lib.expression.api.IConstantNode;
import buildcraft.lib.fluid.Tank;
import buildcraft.lib.gui.elem.ToolTip;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;

/** <b>Porting note:</b> MC 1.21's GUI drawing is deferred ({@link GuiGraphicsExtractor}, created per-frame by the
 * {@code Screen}), has no GL11 scissor/fixed-function calls, and replaced {@code Gui.drawRect}/
 * {@code GuiUtils.drawGradientRect}/{@code ScaledResolution} with {@code GuiGraphicsExtractor.fill}/
 * {@code fillGradient}/{@code enableScissor}. Every drawing method below now takes a {@code GuiGraphicsExtractor}
 * as its first parameter. */
public class GuiUtil {

    public static final IGuiArea AREA_WHOLE_SCREEN;
    private static final Deque<GuiRectangle> scissorRegions = new ArrayDeque<>();

    static {
        AREA_WHOLE_SCREEN = IGuiArea.create(() -> 0, () -> 0, GuiUtil::getScreenWidth, GuiUtil::getScreenHeight);
    }

    /** @return The relative screen width. (Relative - changes with both the window size and the game setting "gui
     *         scale".)
     * <p>
     * <b>Porting note:</b> previously read {@code Minecraft.getInstance().screen.width}, but {@code screen} is
     * {@code @Nullable} (no screen open at all is a real, reachable state) - {@code Window#getGuiScaledWidth()}
     * is the real source {@code Screen.width} itself is populated from, so reading it directly here avoids the
     * null-dereference risk entirely instead of just guarding it. */
    public static int getScreenWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    /** @return The relative screen height. (Relative - changes with both the window size and the game setting "gui
     *         scale".)
     * @see #getScreenWidth() */
    public static int getScreenHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    public static IGuiArea moveRectangleToCentre(GuiRectangle area) {
        final double w = area.width;
        final double h = area.height;

        DoubleSupplier posX = () -> (AREA_WHOLE_SCREEN.getWidth() - w) / 2;
        DoubleSupplier posY = () -> (AREA_WHOLE_SCREEN.getHeight() - h) / 2;

        IGuiPosition position = IGuiPosition.create(posX, posY);
        return IGuiArea.create(position, area.width, area.height);
    }

    public static IGuiArea moveAreaToCentre(IGuiArea area) {
        if (area instanceof GuiRectangle || area instanceof IConstantNode) {
            return moveRectangleToCentre(area.asImmutable());
        }

        DoubleSupplier posX = () -> (AREA_WHOLE_SCREEN.getWidth() - area.getWidth()) / 2;
        DoubleSupplier posY = () -> (AREA_WHOLE_SCREEN.getHeight() - area.getHeight()) / 2;

        return IGuiArea.create(posX, posY, area::getWidth, area::getHeight);
    }

    public static ToolTip createToolTip(Supplier<ItemStack> stackRef) {
        return new ToolTip() {
            @Override
            public void refresh() {
                delegate().clear();
                ItemStack stack = stackRef.get();
                if (!stack.isEmpty()) {
                    delegate().addAll(GuiUtil.getFormattedTooltip(stack));
                }
            }
        };
    }

    /** Draws multiple elements, one after each other. */
    public static <D> void drawVerticallyAppending(IGuiPosition element, Iterable<? extends D> iterable,
        IVerticalAppendingDrawer<D> drawer) {
        double x = element.getX();
        double y = element.getY();
        for (D drawable : iterable) {
            y += drawer.draw(drawable, x, y);
        }
    }

    public static void drawItemStackAt(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        // GuiGraphicsExtractor.item(...) handles GUI item lighting itself - no separate RenderHelper calls needed.
        graphics.item(stack, x, y);
        graphics.itemDecorations(Minecraft.getInstance().font, stack, x, y);
    }

    @FunctionalInterface
    public interface IVerticalAppendingDrawer<D> {
        double draw(D drawable, double x, double y);
    }

    /** Draws a tooltip box on the screen with text in it, exactly matching Mojang's pre-1.21 hovering-tooltip
     * layout/sizing algorithm. Returns the height of the box that was drawn (used by {@link #drawVerticallyAppending}
     * to stack multiple tooltips).
     * <p>
     * <b>Porting note:</b> this draws directly via {@link GuiGraphicsExtractor#fill}/{@link GuiGraphicsExtractor#text}
     * rather than the newer {@code GuiGraphicsExtractor.setTooltipForNextFrame(...)}, since that deferred API only
     * supports a single queued tooltip per frame and doesn't return a height - this method needs to draw several
     * stacked tooltips synchronously and report back how much space each one took.
     *
     * @param textLines the lines of text to be drawn in a hovering tooltip box.
     * @param mouseX the mouse X position
     * @param mouseY the mouse Y position
     * @param screenWidth the available screen width for the tooltip to drawn in
     * @param screenHeight the available screen height for the tooltip to drawn in
     * @param maxTextWidth the maximum width of the text in the tooltip box. Set to a negative number to have no max
     *            width.
     * @param font the font for drawing the text in the tooltip box */
    public static int drawHoveringText(GuiGraphicsExtractor graphics, List<String> textLines, final int mouseX,
        final int mouseY, final int screenWidth, final int screenHeight, final int maxTextWidth, Font font) {
        if (!textLines.isEmpty()) {
            int tooltipTextWidth = 0;

            for (String textLine : textLines) {
                int textLineWidth = font.width(textLine);

                if (textLineWidth > tooltipTextWidth) {
                    tooltipTextWidth = textLineWidth;
                }
            }

            boolean needsWrap = false;

            int titleLinesCount = 1;
            int tooltipX = mouseX + 12;
            if (tooltipX + tooltipTextWidth + 4 > screenWidth) {
                tooltipX = mouseX - 16 - tooltipTextWidth;
                if (tooltipX < 4) // if the tooltip doesn't fit on the screen
                {
                    if (mouseX > screenWidth / 2) {
                        tooltipTextWidth = mouseX - 12 - 8;
                    } else {
                        tooltipTextWidth = screenWidth - 16 - mouseX;
                    }
                    needsWrap = true;
                }
            }

            if (maxTextWidth > 0 && tooltipTextWidth > maxTextWidth) {
                tooltipTextWidth = maxTextWidth;
                needsWrap = true;
            }

            List<FormattedCharSequence> wrappedLines;
            if (needsWrap) {
                int wrappedTooltipWidth = 0;
                List<FormattedCharSequence> wrappedTextLines = new ArrayList<>();
                for (int i = 0; i < textLines.size(); i++) {
                    String textLine = textLines.get(i);
                    List<FormattedCharSequence> wrappedLine = font.split(FormattedText.of(textLine), tooltipTextWidth);
                    if (i == 0) {
                        titleLinesCount = wrappedLine.size();
                    }

                    for (FormattedCharSequence line : wrappedLine) {
                        int lineWidth = font.width(line);
                        if (lineWidth > wrappedTooltipWidth) {
                            wrappedTooltipWidth = lineWidth;
                        }
                        wrappedTextLines.add(line);
                    }
                }
                tooltipTextWidth = wrappedTooltipWidth;
                wrappedLines = wrappedTextLines;

                if (mouseX > screenWidth / 2) {
                    tooltipX = mouseX - 16 - tooltipTextWidth;
                } else {
                    tooltipX = mouseX + 12;
                }
            } else {
                wrappedLines = new ArrayList<>(textLines.size());
                for (String textLine : textLines) {
                    // Porting note: getVisualOrderText() only exists on Component, not the plain FormattedText
                    // that .of(String) returns - Component.literal(...) gives the same plain text wrapped as one.
                    wrappedLines.add(Component.literal(textLine).getVisualOrderText());
                }
            }

            int tooltipY = mouseY - 12;
            int tooltipHeight = 8;

            if (wrappedLines.size() > 1) {
                tooltipHeight += (wrappedLines.size() - 1) * 10;
                if (wrappedLines.size() > titleLinesCount) {
                    tooltipHeight += 2; // gap between title lines and next lines
                }
            }

            if (tooltipY + tooltipHeight + 6 > screenHeight) {
                tooltipY = screenHeight - tooltipHeight - 6;
            }

            final int backgroundColor = 0xF0100010;
            graphics.fill(tooltipX - 3, tooltipY - 4, tooltipX + tooltipTextWidth + 3, tooltipY - 3, backgroundColor);
            graphics.fill(
                tooltipX - 3, tooltipY + tooltipHeight + 3, tooltipX + tooltipTextWidth + 3, tooltipY + tooltipHeight + 4,
                backgroundColor
            );
            graphics.fill(tooltipX - 3, tooltipY - 3, tooltipX + tooltipTextWidth + 3, tooltipY + tooltipHeight + 3, backgroundColor);
            graphics.fill(tooltipX - 4, tooltipY - 3, tooltipX - 3, tooltipY + tooltipHeight + 3, backgroundColor);
            graphics.fill(
                tooltipX + tooltipTextWidth + 3, tooltipY - 3, tooltipX + tooltipTextWidth + 4, tooltipY + tooltipHeight + 3,
                backgroundColor
            );
            final int borderColorStart = 0x505000FF;
            final int borderColorEnd = (borderColorStart & 0xFEFEFE) >> 1 | borderColorStart & 0xFF000000;
            graphics.fillGradient(
                tooltipX - 3, tooltipY - 3 + 1, tooltipX - 3 + 1, tooltipY + tooltipHeight + 3 - 1, borderColorStart,
                borderColorEnd
            );
            graphics.fillGradient(
                tooltipX + tooltipTextWidth + 2, tooltipY - 3 + 1, tooltipX + tooltipTextWidth + 3,
                tooltipY + tooltipHeight + 3 - 1, borderColorStart, borderColorEnd
            );
            graphics.fillGradient(
                tooltipX - 3, tooltipY - 3, tooltipX + tooltipTextWidth + 3, tooltipY - 3 + 1, borderColorStart,
                borderColorStart
            );
            graphics.fillGradient(
                tooltipX - 3, tooltipY + tooltipHeight + 2, tooltipX + tooltipTextWidth + 3, tooltipY + tooltipHeight + 3,
                borderColorEnd, borderColorEnd
            );

            for (int lineNumber = 0; lineNumber < wrappedLines.size(); ++lineNumber) {
                FormattedCharSequence line = wrappedLines.get(lineNumber);
                graphics.text(font, line, tooltipX, tooltipY, -1, true);

                if (lineNumber + 1 == titleLinesCount) {
                    tooltipY += 2;
                }

                tooltipY += 10;
            }

            return tooltipHeight + 5;
        }
        return 0;
    }

    public static void drawHorizontalLine(GuiGraphicsExtractor graphics, int startX, int endX, int y, int color) {
        if (endX < startX) {
            int i = startX;
            startX = endX;
            endX = i;
        }
        graphics.fill(startX, y, endX + 1, y + 1, color);
    }

    public static void drawVerticalLine(GuiGraphicsExtractor graphics, int x, int startY, int endY, int color) {
        if (endY < startY) {
            int i = startY;
            startY = endY;
            endY = i;
        }
        graphics.fill(x, startY + 1, x + 1, endY, color);
    }

    public static void drawRect(GuiGraphicsExtractor graphics, IGuiArea area, int colour) {
        int xMin = (int) area.getX();
        int yMin = (int) area.getY();
        int xMax = (int) area.getEndX();
        int yMax = (int) area.getEndY();
        graphics.fill(xMin, yMin, xMax, yMax, colour);
    }

    /** <b>Porting note:</b> the old 1.12 API drew from "whatever texture is currently bound" - there's no such
     * concept anymore, so this already takes the texture explicitly and delegates straight to {@link
     * GuiGraphicsExtractor#blit(RenderPipeline, Identifier, int, int, float, float, int, int, int, int)} (just
     * converting the {@code double} position/size args to {@code int}, which {@code blit} itself requires). */
    public static void drawTexturedModalRect(
        GuiGraphicsExtractor graphics, Identifier texture, double posX, double posY, double textureX, double textureY,
        double width, double height, int textureWidth, int textureHeight
    ) {
        int x = Mth.floor(posX);
        int y = Mth.floor(posY);
        int u = Mth.floor(textureX);
        int v = Mth.floor(textureY);
        int w = Mth.floor(width);
        int h = Mth.floor(height);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, textureWidth, textureHeight);
    }

    public static void drawFluid(GuiGraphicsExtractor graphics, IGuiArea position, Tank tank) {
        drawFluid(graphics, position, tank.getFluidForRender(), tank.getCapacity());
    }

    public static void drawFluid(GuiGraphicsExtractor graphics, IGuiArea position, FluidStack fluid, int capacity) {
        if (fluid == null || fluid.isEmpty()) return;
        drawFluid(graphics, position, fluid, fluid.getAmount(), capacity);
    }

    public static void drawFluid(
        GuiGraphicsExtractor graphics, IGuiArea position, FluidStack fluid, int amount, int capacity
    ) {
        if (fluid == null || amount <= 0) return;

        double height = amount * position.getHeight() / capacity;

        double startX = position.getX();
        double startY;
        double endX = startX + position.getWidth();
        double endY;

        if (fluid.getFluid().getFluidType().isLighterThanAir()) {
            startY = position.getY() + height;
            endY = position.getY();
        } else {
            startY = position.getEndY();
            endY = startY - height;
        }

        FluidRenderer.drawFluidForGui(graphics, fluid, startX, startY, endX, endY);
    }

    public static AutoGlScissor scissor(GuiGraphicsExtractor graphics, double x, double y, double width, double height) {
        return scissor(graphics, new GuiRectangle(x, y, width, height));
    }

    public static AutoGlScissor scissor(GuiGraphicsExtractor graphics, IGuiArea area) {
        GuiRectangle rect = area.asImmutable();
        scissorRegions.push(rect);
        scissor0(graphics);
        return () -> {
            GuiRectangle last = scissorRegions.pop();
            if (last != rect) {
                throw new IllegalStateException("Popped rectangles in the wrong order!");
            }
            graphics.disableScissor();
            if (!scissorRegions.isEmpty()) {
                scissor0(graphics);
            }
        };
    }

    private static void scissor0(GuiGraphicsExtractor graphics) {
        GuiRectangle total = null;
        for (GuiRectangle rect2 : scissorRegions) {
            if (total == null) {
                total = rect2;
                continue;
            }
            double minX = Math.max(total.x, rect2.x);
            double minY = Math.max(total.y, rect2.y);
            double maxX = Math.min(total.getEndX(), rect2.getEndX());
            double maxY = Math.min(total.getEndY(), rect2.getEndY());
            total = new GuiRectangle(minX, minY, maxX - minX, maxY - minY);
        }
        if (total == null) {
            throw new IllegalStateException("Cannot call scissor0 when there are no more regions!");
        }
        graphics.enableScissor(
            (int) total.getX(), (int) total.getY(), (int) total.getEndX(), (int) total.getEndY()
        );
    }

    public static ISprite subRelative(ISprite sprite, double u, double v, double width, double height, double size) {
        return GuiUtil.subRelative(sprite, u / size, v / size, width / size, height / size);
    }

    public static ISprite subAbsolute(ISprite sprite, double uMin, double vMin, double uMax, double vMax,
        double spriteSize) {
        return GuiUtil.subAbsolute(sprite, uMin / spriteSize, vMin / spriteSize, uMax / spriteSize, vMax / spriteSize);
    }

    public static ISprite subRelative(ISprite sprite, double u, double v, double width, double height) {
        return GuiUtil.subAbsolute(sprite, u, v, u + width, v + height);
    }

    public static ISprite subAbsolute(ISprite sprite, double uMin, double vMin, double uMax, double vMax) {
        if (uMin == 0 && vMin == 0 && uMax == 1 && vMax == 1) {
            return sprite;
        }
        return new SubSprite(sprite, uMin, vMin, uMax, vMax);
    }

    public static SpriteNineSliced slice(ISprite sprite, int uMin, int vMin, int uMax, int vMax, int textureSize) {
        return new SpriteNineSliced(sprite, uMin, vMin, uMax, vMax, textureSize);
    }

    public static SpriteNineSliced slice(ISprite sprite, double uMin, double vMin, double uMax, double vMax,
        double scale) {
        return new SpriteNineSliced(sprite, uMin, vMin, uMax, vMax, scale);
    }

    /** A type of {@link AutoCloseable} that will pop off the current GUI scissor region. */
    public interface AutoGlScissor extends AutoCloseable {
        @Override
        void close();
    }

    /** <b>Porting note:</b> {@code Rarity#color()} is deprecated in favour of {@code getStyleModifier()} (a
     * {@code UnaryOperator<Style>}), since modern text colouring is {@code Style}-based rather than a flat
     * {@code ChatFormatting} prefix - but this method builds a plain {@code List<String>} (legacy formatting
     * codes), not {@code Component}s with real {@code Style}s, so there's no non-deprecated equivalent that
     * fits without restructuring the whole tooltip pipeline to be {@code Component}-based. Kept as-is. */
    @SuppressWarnings("deprecation")
    public static List<String> getFormattedTooltip(ItemStack stack) {
        List<String> list = getUnFormattedTooltip(stack);

        if (!list.isEmpty()) {
            list.set(0, stack.getRarity().color() + list.getFirst());
        }

        for (int i = 1; i < list.size(); ++i) {
            list.set(i, ChatFormatting.GRAY + list.get(i));
        }

        return list;
    }

    public static List<String> getUnFormattedTooltip(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        List<Component> components = Screen.getTooltipFromItem(mc, stack);
        if (components.isEmpty()) {
            return Collections.singletonList(getStackDisplayName(stack));
        }
        List<String> list = new ArrayList<>(components.size());
        for (Component component : components) {
            list.add(component.getString());
        }
        return list;
    }

    public static String getStackDisplayName(ItemStack stack) {
        // Porting note: ItemStack#getDisplayName() is @NonNull now (no more null-for-"no name" case), so the
        // old null guard is dead - kept the method only for source compatibility with existing callers.
        return stack.getDisplayName().getString();
    }

    public static WrappedTextData getWrappedTextData(String text, IFontRenderer fontRenderer, int maxWidth,
        boolean shadow, float scale) {
        List<String> lines = fontRenderer.wrapString(text, maxWidth, shadow, scale);
        return new WrappedTextData(fontRenderer, lines.toArray(new String[0]), shadow, scale, maxWidth,
            (int) (lines.size() * fontRenderer.getFontHeight("Ly") * scale));
    }

    public static class WrappedTextData {
        public final IFontRenderer renderer;
        public final String[] lines;
        public final float scale;
        public final boolean shadow;
        public final int width, height;

        public WrappedTextData(IFontRenderer renderer, String[] lines, boolean shadow, float scale, int width,
            int height) {
            this.renderer = renderer;
            this.lines = lines;
            this.shadow = shadow;
            this.scale = scale;
            this.width = width;
            this.height = height;
        }

        public void drawAt(int x, int y, int colour, boolean centered) {
            for (String line : lines) {
                renderer.drawString(line, x, y, colour, shadow, centered, scale);
                y += Math.round(renderer.getFontHeight(line) * scale);
            }
        }
    }
}
