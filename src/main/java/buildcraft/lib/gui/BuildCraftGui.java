package buildcraft.lib.gui;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

import buildcraft.lib.BCLibSprites;
import buildcraft.lib.expression.api.IVariableNode.IVariableNodeBoolean;
import buildcraft.lib.gui.config.GuiConfigManager;
import buildcraft.lib.gui.elem.ToolTip;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;
import buildcraft.lib.gui.pos.MousePosition;
import buildcraft.lib.misc.GuiUtil;

/** A gui element that allows for easy implementation of an actual {@link Screen} class.
 * <p>
 * This isn't final, although you should generally only subclass this for additional library functionality, not to
 * render out a particular gui.
 * <p>
 * Classes extending {@link Screen} (either directly or indirectly) need to call the following methods:
 * <ul>
 * <li>{@link #tick()} once per tick (usually in Screen#tick</li>
 * <li>{@link #drawBackgroundLayer(GuiGraphicsExtractor, float, int, int, Runnable)} before drawing anything else,
 * except for your own backgrounds</li>
 * <li>{@link #drawElementBackgrounds(GuiGraphicsExtractor)} after {@link #drawBackgroundLayer(GuiGraphicsExtractor,
 * float, int, int, Runnable)}, but before sub-display backgrounds</li>
 * <li>{@link #drawElementForegrounds(GuiGraphicsExtractor, Runnable)} after drawing everything else.</li>
 * <li>{@link #preDrawForeground()} if your base gui class offsets the call to drawing the foreground by the
 * gui's position, for example, AbstractContainerScreen.</li>
 * <li>{@link #postDrawForeground()} after {@link #preDrawForeground()} (and the same rules apply). These two calls
 * should wrap around and calls to this that occur while the gl state is translated.
 * <li>{@link #onMouseClicked(int, int, int)} whenever the mouse is clicked. If this returns true you shouldn't do any
 * other mouse click handling.</li>
 * <li>{@link #onMouseReleased(int, int, int)} whenever the mouse is released.</li>
 * <li>{@link #onMouseDragged(int, int, int, long)} whenever the mouse is dragged.</li>
 * </ul>
 * For both {@link #drawBackgroundLayer(GuiGraphicsExtractor, float, int, int, Runnable)} and
 * {@link #drawElementForegrounds(GuiGraphicsExtractor, Runnable)} the {@link Runnable} passed will only be
 * called once, and its call time will differ based on the {@link #currentMenu}. */
public class BuildCraftGui {

    /** Used to control if this gui should show debugging lines, and other oddities that help development. */
    public static final IVariableNodeBoolean isDebuggingEnabled;

    /** If true then the debug icon will be shown. */
    public static final IVariableNodeBoolean isDebuggingShown;

    static {
        Identifier debugDef = Identifier.fromNamespaceAndPath("buildcraftlib", "base");
        isDebuggingShown = GuiConfigManager.getOrAddBoolean(debugDef, "debugging_is_shown", false);
        isDebuggingEnabled = GuiConfigManager.getOrAddBoolean(debugDef, "debugging_is_enabled", false);
    }

    public static final GuiSpriteScaled SPRITE_DEBUG = new GuiSpriteScaled(BCLibSprites.DEBUG, 16, 16);

    public final Minecraft mc = Minecraft.getInstance();
    public final Screen gui;
    public final MousePosition mouse = new MousePosition();

    /** The area that encompasses the entire screen. */
    public final IGuiArea screenElement;

    /** The area that most of the GUI elements should be in. For most container-based GUIs this will be a rectangle
     * smaller than the entire screen. For GUIs that display outside a world this will probably be the entire
     * screen, and then this will equal the {@link #screenElement}. */
    public final IGuiArea rootElement;

    /** All of the {@link IGuiElement} which will be drawn by this gui. */
    public final List<IGuiElement> shownElements = new ArrayList<>();
    public IMenuElement currentMenu;

    /** Ledger-style elements. */
    public IGuiPosition lowerLeftLedgerPos, lowerRightLedgerPos;
    private float lastPartialTicks;

    public BuildCraftGui(Screen gui, IGuiArea rootElement) {
        this.gui = gui;
        this.screenElement = GuiUtil.AREA_WHOLE_SCREEN;
        this.rootElement = rootElement;

        lowerLeftLedgerPos = rootElement.offset(0, 5);
        lowerRightLedgerPos = rootElement.getPosition(1, -1).offset(0, 5);
    }

    /** Creates a new {@link BuildCraftGui} that uses the entire screen for display. Ledgers are displayed on the
     * opposite side (so that they expand properly). */
    public BuildCraftGui(Screen gui) {
        this.gui = gui;
        this.screenElement = GuiUtil.AREA_WHOLE_SCREEN;
        this.rootElement = screenElement;

        lowerLeftLedgerPos = screenElement.getPosition(1, -1).offset(-5, 5);
        lowerRightLedgerPos = screenElement.offset(5, 5);
    }

    /** Creates a new {@link BuildCraftGui} that takes its {@link #rootElement} from the {@link GuiBC8}'s size.
     * <p>
     * <b>Porting note:</b> previously read the size through {@code GuiBC8}'s own {@code getGuiLeft}/{@code
     * getGuiTop}/{@code getXSize}/{@code getYSize} wrapper methods, which happened to accidentally {@code
     * @Override} {@code AbstractContainerScreen}'s own same-named methods - those are deprecated-for-removal in
     * 1.21+ in favour of the {@code leftPos}/{@code topPos}/{@code imageWidth}/{@code imageHeight} fields
     * directly. Those fields are {@code protected} on {@code AbstractContainerScreen}, declared in a different
     * package to this class - being in the same package as {@link GuiBC8} doesn't help, since only an actual
     * subclass of {@code AbstractContainerScreen} can reach them. {@link GuiBC8#getWindowLeft}/{@code
     * getWindowTop}/{@code getWindowWidth}/{@code getWindowHeight} exist on {@link GuiBC8} itself for exactly
     * that reason - read through those instead. */
    public static IGuiArea createWindowedArea(GuiBC8<?> gui) {
        return IGuiArea.create(gui::getWindowLeft, gui::getWindowTop, gui::getWindowWidth, gui::getWindowHeight);
    }

    /** @return The current partial ticks value. */
    public final float getLastPartialTicks() {
        return lastPartialTicks;
    }

    public void tick() {
        if (currentMenu != null) {
            currentMenu.tick();
        }
        for (IGuiElement element : shownElements) {
            element.tick();
        }
    }

    public List<IGuiElement> getElementsAt(double x, double y) {
        List<IGuiElement> elements = new ArrayList<>();
        IMenuElement m = currentMenu;
        if (m != null) {
            elements.addAll(m.getThisAndChildrenAt(x, y));
            if (m.shouldFullyOverride()) {
                return elements;
            }
        }
        for (IGuiElement elem : shownElements) {
            elements.addAll(elem.getThisAndChildrenAt(x, y));
        }
        return elements;
    }

    private List<ToolTip> getAllTooltips() {
        List<ToolTip> tooltips = new ArrayList<>();

        IMenuElement m = currentMenu;
        if (m != null) {
            m.addToolTips(tooltips);
            if (m.shouldFullyOverride()) {
                return tooltips;
            }
        }

        if (gui instanceof ITooltipElement) {
            ((ITooltipElement) gui).addToolTips(tooltips);
        }
        for (IGuiElement elem : shownElements) {
            elem.addToolTips(tooltips);
        }
        return tooltips;
    }

    private int drawTooltip(GuiGraphicsExtractor graphics, ToolTip tooltip, double x, double y) {
        int _x = (int) Math.round(x);
        int _y = (int) Math.round(y);
        int _w = (int) Math.round(screenElement.getWidth());
        int _h = (int) Math.round(screenElement.getHeight());
        return 4 + GuiUtil.drawHoveringText(graphics, tooltip, _x, _y, _w, _h, -1, mc.font);
    }

    public void drawBackgroundLayer(
        GuiGraphicsExtractor graphics, float partialTicks, int mouseX, int mouseY, Runnable menuBackgroundRenderer
    ) {
        // FIX FOR MC-121719 // https://bugs.mojang.com/browse/MC-121719
        partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // END FIX

        this.lastPartialTicks = partialTicks;
        mouse.setMousePosition(mouseX, mouseY);
        if (currentMenu == null || !currentMenu.shouldFullyOverride()) {
            menuBackgroundRenderer.run();
        }

        if (isDebuggingShown.evaluate()) {
            SPRITE_DEBUG.drawAt(graphics, 0, 0);
            if (isDebuggingEnabled.evaluate()) {
                GuiUtil.drawRect(graphics, new GuiRectangle(0, 0, 16, 16), 0x80FF0000);
            }
        }
    }

    public void drawElementBackgrounds(GuiGraphicsExtractor graphics) {
        for (IGuiElement element : shownElements) {
            if (element != currentMenu) {
                element.drawBackground(graphics, lastPartialTicks);
            }
        }
    }

    public void preDrawForeground() {}

    public void postDrawForeground() {}

    /** @param menuBackgroundRenderer Will be called to draw the background if the current menu returns true from
     *            {@link IMenuElement#shouldFullyOverride()}. This will draw above all of the normal elements. */
    public void drawElementForegrounds(GuiGraphicsExtractor graphics, Runnable menuBackgroundRenderer) {

        for (IGuiElement element : shownElements) {
            if (element != currentMenu) {
                element.drawForeground(graphics, lastPartialTicks);
            }
        }

        IMenuElement m = currentMenu;
        if (m != null) {
            if (m.shouldFullyOverride() && menuBackgroundRenderer != null) {
                menuBackgroundRenderer.run();
            }
            m.drawBackground(graphics, lastPartialTicks);
            m.drawForeground(graphics, lastPartialTicks);
        }

        GuiUtil.drawVerticallyAppending(mouse, getAllTooltips(), (tooltip, x, y) -> drawTooltip(graphics, tooltip, x, y));

        if (isDebuggingEnabled.evaluate()) {
            int x = 6;
            int y = 18;
            List<String> info = new ArrayList<>();
            IntOpenHashSet xAxisFilled = new IntOpenHashSet();
            Font fr = mc.font;
            for (IGuiElement elem : this.getElementsAt(mouse.getX(), mouse.getY())) {
                String name = elem.getDebugInfo(info);
                int sx = (int) elem.getX();
                int sy = (int) elem.getY();
                int ex = sx + (int) elem.getWidth() + 1;
                sx--;
                sy--;

                int colour = (name.hashCode() | 0xFF_00_00_00);

                graphics.text(fr, name, x, y, colour);
                int infoY = y + fr.lineHeight + 2;
                for (String line : info) {
                    graphics.text(fr, line, x, infoY, colour);
                    infoY += fr.lineHeight;
                }

                int w = fr.width(name) + 3;

                int mx = ((sx + 3) >> 2) << 2;
                for (int x2 = mx; x2 < ex; x2 += 4) {
                    if (xAxisFilled.add(x2)) {
                        mx = x2;
                        break;
                    }
                }

                GuiUtil.drawHorizontalLine(graphics, x + w, mx, y + 4, colour);
                GuiUtil.drawVerticalLine(graphics, mx, y + 4, sy, colour);
                y += fr.lineHeight + 2;
                y += fr.lineHeight * info.size();
                info.clear();
            }
        }
    }

    /** @return True if the {@link #currentMenu} {@link IMenuElement#shouldFullyOverride() fully overrides} other mouse
     *         clicks, false otherwise. */
    public boolean onMouseClicked(int mouseX, int mouseY, int mouseButton) {
        mouse.setMousePosition(mouseX, mouseY);

        if (isDebuggingShown.evaluate()) {
            GuiRectangle debugRect = new GuiRectangle(0, 0, 16, 16);
            if (debugRect.contains(mouse)) {
                isDebuggingEnabled.set(!isDebuggingEnabled.evaluate());
            }
        }

        IMenuElement m = currentMenu;
        if (m != null) {
            m.onMouseClicked(mouseButton);
            if (m.shouldFullyOverride()) {
                return true;
            }
        }

        for (IGuiElement element : shownElements) {
            if (element instanceof IInteractionElement) {
                ((IInteractionElement) element).onMouseClicked(mouseButton);
            }
        }
        return false;
    }

    public void onMouseDragged(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        mouse.setMousePosition(mouseX, mouseY);

        IMenuElement m = currentMenu;
        if (m != null) {
            m.onMouseDragged(clickedMouseButton, timeSinceLastClick);
            if (m.shouldFullyOverride()) {
                return;
            }
        }

        for (IGuiElement element : shownElements) {
            if (element instanceof IInteractionElement) {
                ((IInteractionElement) element).onMouseDragged(clickedMouseButton, timeSinceLastClick);
            }
        }
    }

    public void onMouseReleased(int mouseX, int mouseY, int state) {
        mouse.setMousePosition(mouseX, mouseY);

        IMenuElement m = currentMenu;
        if (m != null) {
            m.onMouseReleased(state);
            if (m.shouldFullyOverride()) {
                return;
            }
        }

        for (IGuiElement element : shownElements) {
            if (element instanceof IInteractionElement) {
                ((IInteractionElement) element).onMouseReleased(state);
            }
        }
    }

    public boolean onKeyTyped(char typedChar, int keyCode) {
        boolean action = false;
        IMenuElement m = currentMenu;
        if (m != null) {
            action = m.onKeyPress(typedChar, keyCode);
            if (action && m.shouldFullyOverride()) {
                return true;
            }
        }

        for (IGuiElement element : shownElements) {
            if (element instanceof IInteractionElement) {
                action |= ((IInteractionElement) element).onKeyPress(typedChar, keyCode);
            }
        }
        return action;
    }
}
