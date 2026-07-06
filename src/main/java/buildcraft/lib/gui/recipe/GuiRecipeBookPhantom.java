/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.gui.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import buildcraft.lib.misc.GuiUtil;

/** A simple "browse every known recipe, click one to apply it" panel - used for BC's phantom-slot UIs (e.g. setting
 * the target recipe for an auto-crafting machine), where clicking a recipe should fill phantom/ghost slots rather
 * than actually craft anything.
 *
 * <p><b>Porting note:</b> 1.12's {@code GuiRecipeBook}/{@code RecipeBookPage}/{@code GuiButtonRecipe}/
 * {@code RecipeList} were extended/reflected-into directly (BC didn't have a clean extension point back then
 * either, hence the original reflection hacks). In this MC version, the equivalent vanilla classes
 * ({@code RecipeBookComponent}, {@code RecipeBookPage}, {@code RecipeButton}, {@code RecipeCollection}) are
 * properly designed for subclassing - but {@code RecipeBookComponent<T extends RecipeBookMenu>} requires the
 * owning container menu to extend the concrete class {@code RecipeBookMenu}, which extends
 * {@code AbstractContainerMenu} directly. BuildCraft's own container base, {@code ContainerBC_Neptune}, also
 * extends {@code AbstractContainerMenu} directly - Java doesn't allow extending both, and retrofitting every BC
 * container (dozens of them) to go through {@code RecipeBookMenu} just for the 2 screens that need this would be
 * a mod-wide change for a narrow feature. So this is a small, self-contained replacement instead of a port of
 * vanilla's widgets: it reads the client's already-loaded {@link ClientRecipeBook} directly (no server access
 * needed - confirmed {@link RecipeDisplayEntry#resultItems(ContextMap)} and the {@link RecipeDisplay} ingredient
 * data are both pure client-side data already present for any recipe the recipe book displays) and draws its own
 * minimal grid of item icons using BC's existing {@link GuiUtil#drawItemStackAt} rather than vanilla's
 * {@code RecipeButton} widget. */
public class GuiRecipeBookPhantom {
    private static final int COLS = 5, ROWS = 4;
    private static final int CELL = 25;
    private static final int TAB_WIDTH = 20, TAB_HEIGHT = 18;
    public static final int WIDTH = COLS * CELL;
    public static final int HEIGHT = ROWS * CELL + 16;

    private final Consumer<RecipeDisplay> recipeSetter;
    private final List<RecipeDisplayEntry> allRecipes = new ArrayList<>();
    private boolean visible = false;
    private int page = 0;
    private int x, y;

    public GuiRecipeBookPhantom(Consumer<RecipeDisplay> recipeSetter) {
        this.recipeSetter = recipeSetter;
    }

    /** @param x The x position of the *tab* (when collapsed) / panel (when open). */
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public boolean isVisible() {
        return visible;
    }

    public void toggleVisibility() {
        setVisible(!visible);
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
        if (visible) {
            refresh();
        }
    }

    /** Re-reads the client's recipe book. Should be called whenever new recipes might have been unlocked. */
    public void refresh() {
        allRecipes.clear();
        ClientRecipeBook book = Minecraft.getInstance().player.getRecipeBook();
        for (RecipeCollection collection : book.getCollections()) {
            allRecipes.addAll(collection.getRecipes());
        }
        int perPage = COLS * ROWS;
        int maxPage = Math.max(0, (allRecipes.size() - 1) / perPage);
        page = Mth.clamp(page, 0, maxPage);
    }

    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!visible) {
            graphics.fill(x, y, x + TAB_WIDTH, y + TAB_HEIGHT, 0xCC222222);
            return;
        }
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xCC222222);

        ContextMap context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);
        int perPage = COLS * ROWS;
        int start = page * perPage;
        for (int i = 0; i < perPage && start + i < allRecipes.size(); i++) {
            RecipeDisplayEntry entry = allRecipes.get(start + i);
            int cx = x + (i % COLS) * CELL;
            int cy = y + (i / COLS) * CELL;
            List<ItemStack> results = entry.resultItems(context);
            ItemStack display = results.isEmpty() ? ItemStack.EMPTY : results.getFirst();
            if (!display.isEmpty()) {
                GuiUtil.drawItemStackAt(graphics, display, cx + 4, cy + 4);
            }
        }

        int totalPages = Math.max(1, (allRecipes.size() + perPage - 1) / perPage);
        if (totalPages > 1) {
            Component pageText = Component.literal((page + 1) + " / " + totalPages);
            Minecraft mc = Minecraft.getInstance();
            int textWidth = mc.font.width(pageText);
            graphics.text(mc.font, pageText, x + (WIDTH - textWidth) / 2, y + HEIGHT - 12, 0xFF_FF_FF);
        }
    }

    /** @return True if the click was consumed by this panel. */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        if (!visible) {
            if (mouseX >= x && mouseY >= y && mouseX < x + TAB_WIDTH && mouseY < y + TAB_HEIGHT) {
                setVisible(true);
                return true;
            }
            return false;
        }
        if (mouseX < x || mouseY < y || mouseX >= x + WIDTH || mouseY >= y + HEIGHT) {
            return false;
        }
        int relX = (int) (mouseX - x);
        int relY = (int) (mouseY - y);
        int col = relX / CELL;
        int row = relY / CELL;
        if (col < COLS && row < ROWS) {
            int index = page * COLS * ROWS + row * COLS + col;
            if (index >= 0 && index < allRecipes.size()) {
                recipeSetter.accept(allRecipes.get(index).display());
            }
        }
        return true;
    }

    public boolean hasClickedOutside(double mouseX, double mouseY) {
        if (!visible) {
            return true;
        }
        return mouseX < x || mouseY < y || mouseX >= x + WIDTH || mouseY >= y + HEIGHT;
    }
}
