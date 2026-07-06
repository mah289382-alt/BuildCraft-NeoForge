/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.factory.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.ledger.LedgerHelp;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.recipe.GuiRecipeBookPhantom;

import buildcraft.factory.container.ContainerAutoCraftItems;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21):</b>
 * <ul>
 *   <li>{@code GuiButton} / {@code GuiButtonImage} → {@code AbstractWidget} / {@code ImageButton}</li>
 *   <li>{@code IRecipeShownListener} / {@code GuiRecipeBook} → see {@code GuiRecipeBookPhantom}'s own porting note;
 *       vanilla's {@code RecipeBookComponent} system requires the container to extend the concrete
 *       {@code RecipeBookMenu} class, which conflicts with BC's own {@code ContainerBC_Neptune} base, so this
 *       uses a small self-contained replacement instead.</li>
 *   <li>{@code GlStateManager.disableDepth/enableDepth} → {@code RenderSystem.disableDepthTest/enableDepthTest}</li>
 *   <li>{@code RenderHelper.enableGUIStandardItemLighting} → handled by {@code ItemRenderer} / {@code GuiGraphics}</li>
 *   <li>{@code initGui} / {@code drawScreen} / {@code mouseClicked} → {@code init} / {@code render} / {@code mouseClicked} on {@code Screen}</li>
 *   <li>{@code xSize}, {@code ySize}, {@code guiLeft}, {@code guiTop} → replaced by {@code imageWidth}, {@code imageHeight}, {@code leftPos}, {@code topPos}</li>
 *   <li>{@code IShapedRecipe} (Forge) → {@code ShapedCraftingRecipeDisplay} (the recipe-book's own resolved
 *       display data, not a raw {@code Recipe} - the client doesn't have raw {@code Recipe} access any more,
 *       see {@code GuideCraftingRecipes} for that discovery)</li>
 *   <li>{@code Ingredient.getMatchingStacks()} → {@code SlotDisplay#resolveForFirstStack(ContextMap)}</li>
 * </ul>
 * TODO: Port GUI framework to 1.21 Screen/AbstractContainerScreen system.
 */
public class GuiAutoCraftItems extends GuiBC8<ContainerAutoCraftItems> {
    private static final Identifier TEXTURE_BASE =
        Identifier.parse("buildcraftfactory:textures/gui/autobench_item.png");
    private static final int SIZE_X = 176, SIZE_Y = 197;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);
    // TODO: restore filter overlay icons once drawBackgroundLayer is fully ported
    // private static final GuiIcon ICON_FILTER_OVERLAY_SAME = new GuiIcon(TEXTURE_MISC, 54, 0, 18, 18);
    // private static final GuiIcon ICON_FILTER_OVERLAY_DIFFERENT = new GuiIcon(TEXTURE_MISC, 72, 0, 18, 18);
    private static final GuiIcon ICON_PROGRESS = new GuiIcon(TEXTURE_BASE, SIZE_X, 0, 23, 10);
    private static final GuiRectangle RECT_PROGRESS = new GuiRectangle(90, 47, 23, 10);

    private final GuiRecipeBookPhantom recipeBook = new GuiRecipeBookPhantom(this::sendRecipe);

    public GuiAutoCraftItems(ContainerAutoCraftItems container) {
        super(container, SIZE_X, SIZE_Y);
        mainGui.shownElements.add(new LedgerHelp(mainGui, true));
    }

    @Override
    protected boolean shouldAddHelpLedger() {
        return false;
    }

    /** Translates a recipe display into a 3x3 grid of ItemStacks and sends them to the blueprint slots. */
    private void sendRecipe(RecipeDisplay display) {
        List<SlotDisplay> ingredients;
        int maxX, maxY;
        if (display instanceof ShapedCraftingRecipeDisplay shaped) {
            ingredients = shaped.ingredients();
            maxX = shaped.width();
            maxY = shaped.height();
        } else if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
            ingredients = shapeless.ingredients();
            maxX = 3;
            maxY = 3;
        } else {
            // Not a crafting-table-shaped recipe (e.g. smelting/smithing) - nothing to put in a 3x3 grid.
            return;
        }
        if (ingredients.isEmpty()) {
            return;
        }

        ContextMap context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);
        List<ItemStack> stacks = new ArrayList<>(9);
        int offsetX = maxX == 1 ? 1 : 0;
        int offsetY = maxY == 1 ? 1 : 0;
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                if (x < offsetX || y < offsetY) {
                    stacks.add(ItemStack.EMPTY);
                    continue;
                }
                int i = x - offsetX + (y - offsetY) * maxX;
                if (i >= ingredients.size() || x - offsetX >= maxX) {
                    stacks.add(ItemStack.EMPTY);
                } else {
                    stacks.add(ingredients.get(i).resolveForFirstStack(context));
                }
            }
        }

        container.sendSetPhantomSlots(container.tile.invBlueprint, stacks);
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        ICON_GUI.drawAt(graphics, mainGui.rootElement);
        double progress = container.tile.getProgress(partialTicks);
        drawProgress(RECT_PROGRESS, ICON_PROGRESS, progress, 1);
        // TODO: restore filter overlay rendering once GUI framework is ported
    }

    @Override
    protected void drawForegroundLayerAboveElements(GuiGraphicsExtractor graphics) {
        recipeBook.setPosition(leftPos + imageWidth + 4, topPos);
        recipeBook.render(graphics, 0, 0);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (recipeBook.mouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
