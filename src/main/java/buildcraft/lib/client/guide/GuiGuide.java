/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.client.guide;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.google.common.collect.Queues;

import com.mojang.blaze3d.platform.InputConstants;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import buildcraft.api.core.BCLog;

import buildcraft.lib.BCLibItems;
import buildcraft.lib.client.ToastInformation;
import buildcraft.lib.client.guide.font.FontManager;
import buildcraft.lib.client.guide.font.GuideFont;
import buildcraft.lib.client.guide.font.IFontRenderer;
import buildcraft.lib.client.guide.font.MinecraftFont;
import buildcraft.lib.client.guide.parts.GuideChapter;
import buildcraft.lib.client.guide.parts.GuidePageBase;
import buildcraft.lib.client.guide.parts.contents.GuidePageContents;
import buildcraft.lib.client.sprite.SpriteNineSliced;
import buildcraft.lib.client.sprite.SpriteRaw;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.GuiStack;
import buildcraft.lib.gui.ISimpleDrawable;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.MousePosition;
import buildcraft.lib.guide.GuideBook;
import buildcraft.lib.guide.GuideBookRegistry;
import buildcraft.lib.guide.GuideContentsData;
import buildcraft.lib.misc.GuiUtil;
import buildcraft.lib.misc.GuiUtil.AutoGlScissor;
import buildcraft.lib.misc.LocaleUtil;

public class GuiGuide extends Screen {
    public static final Identifier ICONS_2 = Identifier.parse("buildcraftlib:textures/gui/guide/icons.png");
    public static final Identifier COVER = Identifier.parse("buildcraftlib:textures/gui/guide/cover.png");
    public static final Identifier LEFT_PAGE =
        Identifier.parse("buildcraftlib:textures/gui/guide/left_page.png");
    public static final Identifier RIGHT_PAGE =
        Identifier.parse("buildcraftlib:textures/gui/guide/right_page.png");
    public static final Identifier LEFT_PAGE_BACK =
        Identifier.parse("buildcraftlib:textures/gui/guide/left_page_back.png");
    public static final Identifier RIGHT_PAGE_BACK =
        Identifier.parse("buildcraftlib:textures/gui/guide/right_page_back.png");
    public static final Identifier LEFT_PAGE_FIRST =
        Identifier.parse("buildcraftlib:textures/gui/guide/left_page_first.png");
    public static final Identifier RIGHT_PAGE_LAST =
        Identifier.parse("buildcraftlib:textures/gui/guide/right_page_last.png");
    public static final Identifier NOTE = Identifier.parse("buildcraftlib:textures/gui/guide/note.png");

    public static final GuiIcon BOOK_COVER = new GuiIcon(COVER, 0, 0, 202, 248);
    public static final GuiIcon BOOK_BINDING = new GuiIcon(COVER, 204, 0, 11, 248);

    public static final GuiIcon PAGE_LEFT = new GuiIcon(LEFT_PAGE, 0, 0, 193, 248);
    public static final GuiIcon PAGE_RIGHT = new GuiIcon(RIGHT_PAGE, 0, 0, 193, 248);

    public static final GuiIcon PAGE_LEFT_BACK = new GuiIcon(LEFT_PAGE_BACK, 0, 0, 193, 248);
    public static final GuiIcon PAGE_RIGHT_BACK = new GuiIcon(RIGHT_PAGE_BACK, 0, 0, 193, 248);

    public static final GuiIcon PAGE_LEFT_FIRST = new GuiIcon(LEFT_PAGE_FIRST, 0, 0, 193, 248);
    public static final GuiIcon PAGE_RIGHT_LAST = new GuiIcon(RIGHT_PAGE_LAST, 0, 0, 193, 248);

    public static final int PAGE_WIDTH = 168;
    public static final int PAGE_HEIGHT = 190;

    public static final GuiRectangle PAGE_LEFT_TEXT = new GuiRectangle(23, 25, PAGE_WIDTH, PAGE_HEIGHT);
    public static final GuiRectangle PAGE_RIGHT_TEXT = new GuiRectangle(4, 25, PAGE_WIDTH, PAGE_HEIGHT);

    public static final GuiIcon PEN_UP = new GuiIcon(ICONS_2, 0, 0, 14, 135);
    public static final GuiIcon PEN_ANGLED = new GuiIcon(ICONS_2, 17, 0, 100, 100);

    public static final GuiIcon PEN_HIDDEN_MIN = new GuiIcon(ICONS_2, 0, 4, 10, 5);
    public static final GuiIcon PEN_HIDDEN_MAX = new GuiIcon(ICONS_2, 0, 4, 10, 15);

    public static final GuiIcon TURN_BACK = new GuiIcon(ICONS_2, 23, 139, 18, 10);
    public static final GuiIcon TURN_BACK_HOVERED = new GuiIcon(ICONS_2, 23, 152, 18, 10);

    public static final GuiIcon TURN_FORWARDS = new GuiIcon(ICONS_2, 0, 139, 18, 10);
    public static final GuiIcon TURN_FORWARDS_HOVERED = new GuiIcon(ICONS_2, 0, 152, 18, 10);

    public static final GuiIcon BACK = new GuiIcon(ICONS_2, 48, 139, 17, 9);
    public static final GuiIcon BACK_HOVERED = new GuiIcon(ICONS_2, 48, 152, 17, 9);

    public static final GuiIcon BOX_EMPTY = new GuiIcon(ICONS_2, 0, 164, 16, 16);
    public static final GuiIcon BOX_MINUS = new GuiIcon(ICONS_2, 16, 164, 16, 16);
    public static final GuiIcon BOX_PLUS = new GuiIcon(ICONS_2, 32, 164, 16, 16);
    public static final GuiIcon BOX_TICKED = new GuiIcon(ICONS_2, 48, 164, 16, 16);
    public static final GuiIcon BOX_CHAPTER = new GuiIcon(ICONS_2, 64, 164, 16, 16);

    public static final GuiIcon BOX_SELECTED_EMPTY = new GuiIcon(ICONS_2, 0, 180, 16, 16);
    public static final GuiIcon BOX_SELECTED_MINUS = new GuiIcon(ICONS_2, 16, 180, 16, 16);
    public static final GuiIcon BOX_SELECTED_PLUS = new GuiIcon(ICONS_2, 32, 180, 16, 16);
    public static final GuiIcon BOX_SELECTED_TICKED = new GuiIcon(ICONS_2, 48, 180, 16, 16);
    public static final GuiIcon BOX_SELECTED_CHAPTER = new GuiIcon(ICONS_2, 64, 180, 16, 16);

    public static final SpriteRaw BOX_CODE_SPRITE = new SpriteRaw(ICONS_2, 80, 164, 16, 16, 256);
    public static final GuiIcon BOX_CODE = new GuiIcon(BOX_CODE_SPRITE, 256);
    public static final SpriteNineSliced BOX_CODE_SLICED = new SpriteNineSliced(BOX_CODE_SPRITE, 4, 4, 12, 12, 16);

    public static final GuiIcon BORDER_TOP_LEFT = new GuiIcon(ICONS_2, 0, 196, 13, 13);
    public static final GuiIcon BORDER_TOP_RIGHT = new GuiIcon(ICONS_2, 13, 196, 13, 13);
    public static final GuiIcon BORDER_BOTTOM_LEFT = new GuiIcon(ICONS_2, 0, 209, 13, 13);
    public static final GuiIcon BORDER_BOTTOM_RIGHT = new GuiIcon(ICONS_2, 13, 209, 13, 13);

    public static final GuiIcon ORDER_TYPE = new GuiIcon(ICONS_2, 0, 0, 14, 14);
    public static final GuiIcon ORDER_MOD_TYPE = new GuiIcon(ICONS_2, 14, 0, 14, 14);
    public static final GuiIcon ORDER_ALPHABETICAL = new GuiIcon(ICONS_2, 28, 0, 14, 14);

    public static final GuiIcon EXPANDED_ARROW = new GuiIcon(ICONS_2, 96, 164, 16, 16);
    public static final GuiIcon CLOSED_ARROW = new GuiIcon(ICONS_2, 96, 180, 16, 16);

    public static final GuiIcon CHAPTER_MARKER = new GuiIcon(ICONS_2, 0, 56, 32, 32);
    public static final GuiIcon CHAPTER_MARKER_LEFT = new GuiIcon(ICONS_2, 0, 56, 24, 32);
    public static final GuiIcon CHAPTER_MARKER_RIGHT = new GuiIcon(ICONS_2, 8, 56, 24, 32);

    public static final SpriteNineSliced CHAPTER_MARKER_9;
    public static final SpriteNineSliced CHAPTER_MARKER_9_LEFT;
    public static final SpriteNineSliced CHAPTER_MARKER_9_RIGHT;

    public static final GuiIcon NOTE_PAGE = new GuiIcon(NOTE, 0, 0, 131, 164);
    public static final GuiIcon NOTE_UNDERLAY = new GuiIcon(ICONS_2, 0, 1, 3, 4);
    public static final GuiIcon NOTE_OVERLAY = new GuiIcon(ICONS_2, 0, 1, 2, 3);

    public static final GuiIcon SEARCH_ICON = new GuiIcon(ICONS_2, 26, 196, 12, 12);
    public static final GuiIcon SEARCH_TAB_CLOSED = new GuiIcon(ICONS_2, 58, 196, 14, 6);
    public static final GuiIcon SEARCH_TAB_OPEN = new GuiIcon(ICONS_2, 40, 209, 106, 14);

    public static final GuiIcon[] ORDERS = { ORDER_TYPE, ORDER_MOD_TYPE, ORDER_ALPHABETICAL };

    public static final GuiRectangle BACK_POSITION = new GuiRectangle(
        PAGE_LEFT.width - BACK.width / 2.0, PAGE_LEFT.height - BACK.height - 2, BACK.width, BACK.height
    );

    public static final TypeOrder[] SORTING_TYPES = { //
        new TypeOrder("buildcraft.guide.order.type_subtype", ETypeTag.TYPE, ETypeTag.SUB_TYPE), //
        new TypeOrder("buildcraft.guide.order.mod_type", ETypeTag.MOD, ETypeTag.TYPE), //
        new TypeOrder("buildcraft.guide.order.alphabetical")//
    };

    public static final IGuiArea FLOATING_CHAPTER_MENU;

    private static final float BOOK_OPEN_TIME = 10f; // 20

    static {
        CHAPTER_MARKER_9 = new SpriteNineSliced(CHAPTER_MARKER.sprite, 8, 8, 24, 24, 32);
        CHAPTER_MARKER_9_LEFT = new SpriteNineSliced(CHAPTER_MARKER_LEFT.sprite, 8, 8, 24, 24, 24, 32);
        CHAPTER_MARKER_9_RIGHT = new SpriteNineSliced(CHAPTER_MARKER_RIGHT.sprite, 0, 8, 16, 24, 24, 32);

        FLOATING_CHAPTER_MENU = GuiUtil.moveRectangleToCentre(
            new GuiRectangle((PAGE_LEFT_TEXT.width + PAGE_RIGHT_TEXT.width) / 2, PAGE_LEFT.height - 20)
        );
    }

    public final MousePosition mouse = new MousePosition();

    public final GuideBook book;
    public final GuideContentsData bookData;

    public TypeOrder sortingOrder = SORTING_TYPES[0];
    private boolean isOpen = false;
    private boolean isOpening = false;
    private boolean showingContentsMenu = false;

    /** Float between -90 and 90 */
    private float openingAngleLast = -90, openingAngleNext = -90;

    public int minX, minY;
    public ItemStack tooltipStack = null;
    public final List<List<String>> tooltips = new ArrayList<>();

    private final Deque<GuidePageBase> pages = Queues.newArrayDeque();
    private final List<GuideChapter> chapters = new ArrayList<>();
    private GuidePageBase currentPage;
    private final IFontRenderer currentFont = FontManager.INSTANCE.getOrLoadFont("SansSerif", 9);
    private float lastPartialTicks;

    public GuiGuide() {
        this((GuideBook) null);
    }

    public GuiGuide(String bookName) {
        this(GuideBookRegistry.INSTANCE.getBook(bookName));
    }

    private GuiGuide(@Nullable GuideBook book) {
        super(Component.empty());
        this.book = book;
        this.bookData = book != null ? book.data : GuideManager.BOOK_ALL_DATA;
        openPage(new GuidePageContents(this));
    }

    public void openPage(GuidePageBase page) {
        if (currentPage != null && currentPage.shouldPersistHistory()) {
            pages.push(currentPage);
        }
        setPageInternal(page);
    }

    public void closePage() {
        if (pages.isEmpty()) {
            this.minecraft.setScreen(null);
        } else {
            setPageInternal(pages.pop());
        }
    }

    public void goBackToMenu() {
        GuidePageBase newPage = currentPage;
        while (!pages.isEmpty()) {
            newPage = pages.pop();
        }
        setPageInternal(newPage);
    }

    private void setPageInternal(GuidePageBase page) {
        currentPage = page;
        refreshChapters();
    }

    public GuidePageBase getCurrentPage() {
        return currentPage;
    }

    public IFontRenderer getCurrentFont() {
        return this.currentFont;
    }

    public List<GuideChapter> getChapters() {
        return chapters;
    }

    public void refreshChapters() {
        chapters.clear();
        chapters.addAll(currentPage.getChapters());
    }

    @Override
    public void tick() {
        super.tick();
        if (isOpen) {
            currentPage.updateScreen();
            for (GuideChapter chapter : chapters) {
                chapter.updateScreen();
            }
        } else if (isOpening) {
            openingAngleLast = openingAngleNext;
            openingAngleNext += 180 / BOOK_OPEN_TIME;
        }
        if (currentPage != null) {
            setupFontRenderer();
            currentPage.tick();
        }
    }

    public boolean isSmallScreen() {
        return this.minecraft.getWindow().getGuiScaledWidth() < 590;
    }

    // Porting note: net.minecraft.client.gui.screens is @NullMarked; this codebase doesn't annotate with
    // JSpecify, so the override below isn't itself annotated and trips the IDE's "not annotated overrides
    // @NullMarked parameter" warning - suppressed rather than adopting JSpecify project-wide.
    @SuppressWarnings("NullableProblems")
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        lastPartialTicks = partialTicks;
        minX = (width - PAGE_LEFT.width * 2) / 2;
        minY = (height - BOOK_COVER.height) / 2;
        mouse.setMousePosition(mouseX, mouseY);
        // Neither GuideFont nor MinecraftFont (whichever FontManager handed back as currentFont) take a
        // GuiGraphicsExtractor in IFontRenderer's contract - see their matching porting notes - so the current
        // frame's graphics has to be pushed into whichever one it is here, once per frame, before any of the
        // many drawString calls scattered across this class/GuidePageBase/GuideChapter (all reached via this
        // one shared currentFont instance).
        if (currentFont instanceof GuideFont guideFont) {
            guideFont.setGraphics(graphics);
        } else if (currentFont instanceof MinecraftFont minecraftFont) {
            minecraftFont.setGraphics(graphics);
        }
        try {
            if (isOpen) {
                drawOpen(graphics, partialTicks);
            } else if (isOpening) {
                drawOpening(graphics, partialTicks);
            } else {
                drawCover(graphics);
            }
        } catch (Throwable t) {
            BCLog.logger.error("[lib.guide] Failed to render the guide book", t);
            throw new RuntimeException(t);
        }
    }

    public float getLastPartialTicks() {
        return this.lastPartialTicks;
    }

    public void drawTooltip(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        graphics.setTooltipForNextFrame(font, stack, x, y);
    }

    private void drawCover(GuiGraphicsExtractor graphics) {
        minX = (width - BOOK_COVER.width) / 2;
        minY = (height - BOOK_COVER.height) / 2;

        BOOK_COVER.drawAt(graphics, minX, minY);
    }

    private void drawOpening(GuiGraphicsExtractor graphics, float partialTicks) {
        minX = (width - BOOK_COVER.width) / 2;
        minY = (height - BOOK_COVER.height) / 2;

        float openingAngle = openingAngleLast * (1 - partialTicks) + openingAngleNext * partialTicks;
        float sin = Mth.sin((float) (openingAngle * Math.PI / 180));
        if (sin < 0) {
            sin *= -1;
        }
        if (openingAngle >= 90) {
            isOpen = true;
        }
        if (openingAngle < 0) {
            minX = (width - BOOK_COVER.width) / 2;
            minY = (height - BOOK_COVER.height) / 2;

            int coverWidth = (int) (sin * BOOK_COVER.width);
            sin = 1 - sin;
            float offset = sin * 50;
            int bindingWidth = (int) (sin * BOOK_BINDING.width);

            PAGE_RIGHT.drawAt(graphics, minX + BOOK_COVER.width - PAGE_RIGHT.width, minY);

            BOOK_COVER.drawCustomQuad(
                graphics, minX, minY + BOOK_COVER.height, minX + coverWidth, minY + BOOK_COVER.height + offset,
                minX + coverWidth, minY - offset, minX, minY
            );

            BOOK_BINDING.drawScaledInside(
                graphics, (int) (minX + coverWidth - bindingWidth * 0.5), (int) (minY - offset), bindingWidth,
                (int) (BOOK_BINDING.height + offset * 2)
            );

        } else if (openingAngle == 0) {
            minX = (width - BOOK_COVER.width) / 2;
            minY = (height - BOOK_COVER.height) / 2;

            PAGE_RIGHT.drawAt(graphics, minX + BOOK_COVER.width - PAGE_LEFT.width, minY);
            BOOK_COVER.drawAt(graphics, minX, minY);
        } else if (openingAngle > 0) {
            int pageWidth = (int) (sin * PAGE_LEFT.width);
            int bindingWidth = (int) ((1 - sin) * BOOK_BINDING.width);

            float offset = (1 - sin) * 50;

            minX = (width - PAGE_LEFT.width - pageWidth) / 2;
            minY = (height - BOOK_COVER.height) / 2;

            PAGE_RIGHT.drawAt(graphics, minX + pageWidth + bindingWidth, minY);

            PAGE_LEFT.drawCustomQuad(
                graphics, minX + bindingWidth, minY + PAGE_LEFT.height + offset, minX + bindingWidth + pageWidth,
                minY + PAGE_LEFT.height, minX + bindingWidth + pageWidth, minY, minX + bindingWidth, minY - offset
            );

            BOOK_BINDING.drawScaledInside(
                graphics, (int) (minX + bindingWidth * 0.5), (int) (minY - offset), bindingWidth,
                (int) (BOOK_BINDING.height + offset * 2)
            );
        }
    }

    private void drawOpen(GuiGraphicsExtractor graphics, float partialTicks) {

        int cp = currentPage.getPage();
        int pc = currentPage.getPageCount();
        boolean isHalfPageShown = cp + 1 == pc;
        {
            (cp == 0 ? PAGE_LEFT_FIRST : PAGE_LEFT).drawAt(graphics, minX, minY);
            final GuiIcon lastPageIcon;
            if (cp + 2 == pc) {
                lastPageIcon = PAGE_RIGHT_LAST;
            } else if (isHalfPageShown) {
                lastPageIcon = PAGE_RIGHT_BACK;
            } else {
                lastPageIcon = PAGE_RIGHT;
            }

            lastPageIcon.drawAt(graphics, minX + PAGE_LEFT.width, minY);
        }

        // Now draw the actual contents of the book
        String title = currentPage.getTitle();
        if (title != null) {
            final int x;
            int titleWidth = currentFont.getStringWidth(title);
            if (isHalfPageShown) {
                x = (int) (minX + PAGE_LEFT_TEXT.x + (PAGE_LEFT_TEXT.width - titleWidth) / 2);
            } else {
                x = (width - titleWidth) / 2;
            }
            currentFont.drawString(title, x, minY + 12, 0x90816a);
        }

        tooltipStack = null;
        tooltips.clear();
        setupFontRenderer();
        for (GuideChapter chapter : chapters) {
            chapter.reset();
        }

        currentPage.renderFirstPage(
            graphics, minX + (int) PAGE_LEFT_TEXT.x, minY + (int) PAGE_LEFT_TEXT.y, (int) PAGE_LEFT_TEXT.width,
            (int) PAGE_LEFT_TEXT.height
        );
        int secondPageX = minX + PAGE_LEFT.width + (int) PAGE_RIGHT_TEXT.x;
        if (!isHalfPageShown) {
            currentPage.renderSecondPage(
                graphics, secondPageX, minY + (int) PAGE_RIGHT_TEXT.y, (int) PAGE_RIGHT_TEXT.width,
                (int) PAGE_RIGHT_TEXT.height
            );
        }

        boolean drawContents = true;
        boolean smallScreen = isSmallScreen();
        if (smallScreen) {
            drawContents = showingContentsMenu;

            String str = LocaleUtil.localize("buildcraft.guide.chapter_list");
            if (showingContentsMenu) {
                CHAPTER_MARKER_9.draw(graphics, FLOATING_CHAPTER_MENU);
                currentFont.drawString(
                    str, (int) FLOATING_CHAPTER_MENU.getX() + 7, (int) FLOATING_CHAPTER_MENU.getY() + 7, 0
                );
            } else {
                boolean isHovered = new GuiRectangle(secondPageX, minY, 80, 10).contains(mouse);
                int hoverOffset = isHovered ? -5 : 0;
                int y = minY + hoverOffset;

                int strWidth = currentFont.getStringWidth(str);
                try (AutoGlScissor unusedScissor = GuiUtil.scissor(graphics, secondPageX, 0, strWidth + 20, minY + 10)) {
                    CHAPTER_MARKER_9.draw(graphics, secondPageX, y, strWidth + 20, 100);
                    currentFont.drawString(str, secondPageX + 10, y + 3, 0);
                }
            }
        }

        if (drawContents) {
            int chapterIndex = 0;
            for (GuideChapter chapter : chapters) {
                if (chapter.hasParent()) {
                    continue;
                }
                chapterIndex += chapter.draw(graphics, chapterIndex, partialTicks, smallScreen);
            }
        }

        // Draw the back button if there are any pages on the stack
        if (!pages.isEmpty()) {
            GuiIcon icon = BACK;
            IGuiArea position = BACK_POSITION.offset(minX, minY);
            if (position.contains(mouse)) {
                icon = BACK_HOVERED;
            }
            icon.drawAt(graphics, position);
        }

        if (tooltipStack != null) {
            graphics.setTooltipForNextFrame(font, tooltipStack, (int) mouse.getX(), (int) mouse.getY());
        } else if (!tooltips.isEmpty()) {
            int y = (int) mouse.getY();
            for (List<String> tooltip : tooltips) {
                List<Component> components = tooltip.stream()
                    .map(Component::literal)
                    .collect(Collectors.toList());
                graphics.setComponentTooltipForNextFrame(font, components, (int) mouse.getX(), y);
                y += tooltip.size() * font.lineHeight + 10;
            }
        }
    }

    public void setupFontRenderer() {
        currentPage.setFontRenderer(currentFont);
    }

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mouseX = (int) event.x();
        int mouseY = (int) event.y();
        int mouseButton = event.button();
        mouse.setMousePosition(mouseX, mouseY);
        // Primary mouse button
        if (mouseButton == 0) {
            if (isOpen) {
                int page0xMin = this.minX + (int) PAGE_LEFT_TEXT.x;
                int page0xMax = page0xMin + (int) PAGE_LEFT_TEXT.width;
                int page1xMin = this.minX + PAGE_LEFT.width + (int) PAGE_RIGHT_TEXT.x;
                int page1xMax = page1xMin + (int) PAGE_RIGHT_TEXT.width;
                int pageYMin = this.minY + (int) PAGE_RIGHT_TEXT.y;
                int pageYMax = pageYMin + (int) PAGE_RIGHT_TEXT.height;

                GuidePageBase current = currentPage;
                current.setFontRenderer(currentFont);
                // Always false: the editing-mode feature this flag would control was never wired up to
                // toggle it (see e.g. the unused PEN_* icon constants above).
                boolean isEditing = false;

                for (GuideChapter chapter : chapters) {
                    int clickResult = chapter.handleClick();
                    if (clickResult > 0) {
                        if (showingContentsMenu && clickResult == 1) {
                            showingContentsMenu = false;
                        }
                        return true;
                    }
                }

                if (isSmallScreen()) {
                    if (showingContentsMenu) {
                        double menuWidth = (PAGE_LEFT_TEXT.width + PAGE_RIGHT_TEXT.width) / 2;
                        double menuHeight = PAGE_LEFT.height - 20;
                        IGuiArea menuRect = GuiUtil.moveRectangleToCentre(new GuiRectangle(menuWidth, menuHeight));
                        if (!menuRect.contains(mouse)) {
                            showingContentsMenu = false;
                            return true;
                        }
                        return true;
                    } else {
                        int secondPageX = minX + PAGE_LEFT.width + (int) PAGE_RIGHT_TEXT.x;
                        if (new GuiRectangle(secondPageX, minY, 80, 10).contains(mouse)) {
                            showingContentsMenu = true;
                            return true;
                        }
                    }
                }

                current.handleMouseClick(
                    page0xMin, pageYMin, page0xMax - page0xMin, pageYMax - pageYMin, mouseX, mouseY,
                    mouseButton, currentPage.getPage(), isEditing
                );
                current.handleMouseClick(
                    page1xMin, pageYMin, page1xMax - page1xMin, pageYMax - pageYMin, mouseX, mouseY,
                    mouseButton, currentPage.getPage() + 1, isEditing
                );

                if ((!pages.isEmpty()) && BACK_POSITION.offset(minX, minY).contains(mouse)) {
                    closePage();
                }

            } else {
                if (
                    mouseX >= minX && mouseY >= minY && mouseX <= minX + BOOK_COVER.width && mouseY <= minY
                        + BOOK_COVER.height
                ) {
                    if (isOpening) {
                        isOpen = true;
                    }
                    isOpening = true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @SuppressWarnings("NullableProblems")
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (super.keyPressed(event)) {
            return true;
        }
        int keyCode = event.key();
        if (currentPage.keyTyped((char) 0, keyCode)) {
            return true;
        }
        // F3+T reloads the guide
        if (keyCode == GLFW.GLFW_KEY_T
                && InputConstants.isKeyDown(this.minecraft.getWindow(), GLFW.GLFW_KEY_F3)) {
            GuideManager.INSTANCE.reload();
            while (true) {
                currentPage = currentPage.createReloaded();
                if (currentPage != null) {
                    break;
                }
                currentPage = pages.poll();
                if (currentPage == null) {
                    throw new IllegalStateException("Didn't find the contents page!");
                }
            }
            GuidePageBase[] history = pages.toArray(new GuidePageBase[0]);
            pages.clear();
            for (GuidePageBase guidePageBase : history) {
                GuidePageBase page = guidePageBase.createReloaded();
                if (page != null) {
                    pages.add(page);
                }
            }
            refreshChapters();
            ISimpleDrawable icon = null;
            if (BCLibItems.guide != null) {
                GuiStack stackIcon = new GuiStack(new ItemStack(BCLibItems.guide.get()));
                icon = (graphics, x, y) -> stackIcon.drawAt(graphics, x + 8, y + 8);
            }
            this.minecraft.getToastManager().addToast(new ToastInformation("buildcraft.guide_book.reloaded", icon));
            return true;
        }
        if (this.minecraft.options.keyLeft.matches(event)) {
            currentPage.lastPage();
            return true;
        } else if (this.minecraft.options.keyRight.matches(event)) {
            currentPage.nextPage();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
