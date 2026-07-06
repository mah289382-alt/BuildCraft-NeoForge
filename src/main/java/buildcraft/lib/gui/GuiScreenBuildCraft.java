package buildcraft.lib.gui;

import java.util.function.Function;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import buildcraft.lib.gui.json.BuildCraftJsonGui;
import buildcraft.lib.gui.ledger.LedgerHelp;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.misc.GuiUtil;

/** Reference implementation for a gui that delegates to a {@link BuildCraftGui} for most of its functionality.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b> mirrors the same set of changes already applied to the
 * sibling {@link GuiBC8} (the {@code AbstractContainerScreen} equivalent of this class) - see its own porting
 * notes for the reasoning behind each one. In short: {@code Screen} has no no-arg constructor any more (a title
 * {@link Component} is required); {@code updateScreen()}/{@code drawScreen(int, int, float)} were renamed to
 * {@code tick()}/{@code extractRenderState(GuiGraphicsExtractor, int, int, float)}; {@code mouseClicked(int, int,
 * int)}/{@code mouseReleased(int, int, int)}/{@code mouseClickMove(int, int, int, long)}/{@code keyTyped(char,
 * int)} were replaced by the record-based {@code mouseClicked}/{@code mouseDragged}/{@code mouseReleased}({@link
 * MouseButtonEvent})/{@code keyPressed}({@link KeyEvent}); and the background is now drawn automatically by
 * {@code Screen} itself before {@code extractRenderState} runs (see {@code Screen#extractBackground}), so the old
 * {@code drawMenuBackground()}/{@code drawBackground(0)} call is gone entirely rather than ported. */
public class GuiScreenBuildCraft extends Screen {

    public final BuildCraftGui mainGui;

    /** Creates a new {@link GuiScreenBuildCraft} that will occupy the entire screen. */
    public GuiScreenBuildCraft() {
        this(BuildCraftGui::new);
    }

    /** Creates a new {@link GuiScreenBuildCraft} that will occupy the given {@link IGuiArea} Call
     * {@link GuiUtil#moveAreaToCentre(IGuiArea)} if you want a centred gui. (Ignoring ledgers, which will display off
     * to the side) */
    public GuiScreenBuildCraft(IGuiArea area) {
        this(g -> new BuildCraftGui(g, area));
    }

    public GuiScreenBuildCraft(Function<GuiScreenBuildCraft, BuildCraftGui> constructor) {
        super(Component.empty());
        this.mainGui = constructor.apply(this);
        standardLedgerInit();
    }

    /** Creates a new gui that will load its elements from the given json resource. */
    public GuiScreenBuildCraft(Identifier jsonGuiDef) {
        super(Component.empty());
        this.mainGui = new BuildCraftJsonGui(this, jsonGuiDef);
        standardLedgerInit();
    }

    /** Creates a new gui that will load its elements from the given json resource. Like
     * {@link #GuiScreenBuildCraft(IGuiArea)} this will occupy only the given {@link IGuiArea} */
    public GuiScreenBuildCraft(Identifier jsonGuiDef, IGuiArea area) {
        super(Component.empty());
        this.mainGui = new BuildCraftJsonGui(this, area, jsonGuiDef);
        standardLedgerInit();
    }

    private void standardLedgerInit() {
        if (shouldAddHelpLedger()) {
            mainGui.shownElements.add(new LedgerHelp(mainGui, false));
        }
    }

    protected boolean shouldAddHelpLedger() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        mainGui.tick();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        mainGui.drawBackgroundLayer(graphics, partialTicks, mouseX, mouseY, () -> {});
        mainGui.drawElementBackgrounds(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        mainGui.preDrawForeground();
        mainGui.drawElementForegrounds(graphics, () -> {});
        mainGui.postDrawForeground();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        mainGui.onMouseClicked((int) event.x(), (int) event.y(), event.button());
        return handled;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean handled = super.mouseReleased(event);
        mainGui.onMouseReleased((int) event.x(), (int) event.y(), event.button());
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        boolean handled = super.mouseDragged(event, dragX, dragY);
        // Porting note: timeSinceLastClick isn't available from MouseButtonEvent any more - see GuiBC8's
        // identical note. 0 is acceptable here too, for the same reason.
        mainGui.onMouseDragged((int) event.x(), (int) event.y(), event.button(), 0L);
        return handled;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (mainGui.onKeyTyped((char) 0, event.key())) return true;
        return super.keyPressed(event);
    }
}
