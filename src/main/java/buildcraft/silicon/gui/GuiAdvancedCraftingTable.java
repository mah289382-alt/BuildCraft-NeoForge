/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.silicon.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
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
import buildcraft.lib.registry.TagManager;

import buildcraft.silicon.container.ContainerAdvancedCraftingTable;

/** <b>Porting note (Forge 1.12.2 -&gt; NeoForge 1.21):</b> mirrors the already-ported {@code GuiAutoCraftItems}
 * exactly - see its own porting note for the full explanation of why {@code IRecipeShownListener}/
 * {@code GuiRecipeBook} (vanilla's extension-point-based recipe book, requiring the container to extend the
 * concrete {@code RecipeBookMenu}) is replaced entirely by the small self-contained {@code GuiRecipeBookPhantom}
 * instead of ported. That redesign also drops the {@code widthTooNarrow}-driven GUI-width-reflow logic this
 * file used to have - {@code GuiRecipeBookPhantom} is a small fixed-size toggleable tab/panel, not a
 * width-reflowing component, so it's just positioned beside the GUI unconditionally (same as
 * {@code GuiAutoCraftItems}). {@code IShapedRecipe}/{@code Recipe#getIngredients}/
 * {@code Ingredient#getMatchingStacks} -&gt; {@code ShapedCraftingRecipeDisplay}/{@code
 * ShapelessCraftingRecipeDisplay} (the client only has resolved display data, not raw {@code Recipe} access -
 * see {@code GuideCraftingRecipes}'s porting note) and {@code SlotDisplay#resolveForFirstStack(ContextMap)}.
 * {@code GuiButton}/{@code GuiButtonImage}/{@code actionPerformed} -&gt; dropped along with the recipe-book
 * toggle button, since {@code GuiRecipeBookPhantom} now handles its own open/closed toggle internally via its
 * tab-click area in {@code mouseClicked}, the same as {@code GuiAutoCraftItems}. {@code initGui}/{@code
 * updateScreen}/{@code drawScreen}/{@code keyTyped}/{@code handleMouseClick}/{@code isPointInRegion}/{@code
 * hasClickedOutside}/{@code onGuiClosed} (all dropped along with the corresponding now-removed
 * {@code GuiRecipeBookPhantom} hooks they forwarded to) -&gt; {@code drawBackgroundLayer}/{@code
 * drawForegroundLayer}/{@code drawForegroundLayerAboveElements}/{@code mouseClicked} on the modern
 * {@code GuiBC8}. {@code xSize}/{@code ySize}/{@code guiLeft}/{@code guiTop} fields -&gt; {@code imageWidth}/
 * {@code imageHeight}/{@code leftPos}/{@code topPos} (read directly - bypassing the deprecated-for-removal
 * same-named getters on {@code AbstractContainerScreen}). {@code fontRenderer} field -&gt; {@code
 * getFontRenderer()}.
 * {@code TagManager.get(...)} -&gt; {@code TagManager.getTag(...)} (renamed). {@code I18n.format(...)} -&gt;
 * {@code I18n.get(...)} (renamed). The bottom-anchored "drains downward" progress bar (originally a manual
 * {@code drawCutInside} crop, distinct from {@code GuiBC8#drawProgress}'s simpler origin-anchored growth) is
 * kept as the same manual crop, just with {@code graphics} threaded through. */
public class GuiAdvancedCraftingTable extends GuiBC8<ContainerAdvancedCraftingTable> {
    private static final Identifier TEXTURE_BASE = Identifier.parse("buildcraftsilicon:textures/gui/advanced_crafting_table.png");
    private static final int SIZE_X = 176, SIZE_Y = 241;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE_BASE, 0, 0, SIZE_X, SIZE_Y);
    private static final GuiIcon ICON_PROGRESS = new GuiIcon(TEXTURE_BASE, SIZE_X, 0, 4, 70);
    private static final GuiRectangle RECT_PROGRESS = new GuiRectangle(164, 7, 4, 70);

    private final GuiRecipeBookPhantom recipeBook = new GuiRecipeBookPhantom(this::sendRecipe);

    public GuiAdvancedCraftingTable(ContainerAdvancedCraftingTable container) {
        super(container, SIZE_X, SIZE_Y);
        mainGui.shownElements.add(new LedgerHelp(mainGui, true));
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
    protected boolean shouldAddHelpLedger() {
        // Don't add it on the left side because it clashes with the recipe book
        return false;
    }

    @Override
    protected void drawBackgroundLayer(GuiGraphicsExtractor graphics, float partialTicks) {
        ICON_GUI.drawAt(graphics, mainGui.rootElement);

        long target = container.tile.getTarget();
        if (target != 0) {
            double v = (double) container.tile.power / target;
            ICON_PROGRESS.drawCutInside(
                graphics,
                new GuiRectangle(
                    RECT_PROGRESS.x,
                    (int) (RECT_PROGRESS.y + RECT_PROGRESS.height * Math.max(1 - v, 0)),
                    RECT_PROGRESS.width,
                    (int) Math.ceil(RECT_PROGRESS.height * Math.min(v, 1))
                ).offset(mainGui.rootElement)
            );
        }
    }

    @Override
    protected void drawForegroundLayer(GuiGraphicsExtractor graphics) {
        String title = I18n.get("tile." + TagManager.getTag("block.advanced_crafting_table", TagManager.EnumTagType.UNLOCALIZED_NAME) + ".name");
        int width = getFontRenderer().width(title);
        drawString(getFontRenderer(), title, leftPos + (imageWidth - width) / 2.0, topPos + 5, 0x404040);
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
