package buildcraft.builders.gui;

import net.minecraft.resources.Identifier;

import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.button.IButtonBehaviour;
import buildcraft.lib.gui.button.IButtonClickEventListener;
import buildcraft.lib.gui.json.BuildCraftJsonGui;
import buildcraft.lib.gui.json.SpriteDelegate;
import buildcraft.lib.misc.collect.TypedKeyMap;

import buildcraft.builders.container.ContainerFillerPlanner;
import buildcraft.builders.filler.FillerStatementContext;

public class GuiFillerPlanner extends GuiBC8<ContainerFillerPlanner> {
    private static final Identifier LOCATION = Identifier.parse("buildcraftbuilders:gui/filler_planner.json");
    private static final SpriteDelegate SPRITE_PATTERN = new SpriteDelegate();

    public GuiFillerPlanner(ContainerFillerPlanner container) {
        super(container, LOCATION);

        BuildCraftJsonGui jsonGui = (BuildCraftJsonGui) mainGui;
        preLoad(jsonGui);
        jsonGui.load();
    }

    protected void preLoad(BuildCraftJsonGui json) {
        TypedKeyMap<String, Object> properties = json.properties;
        FunctionContext context = json.context;

        properties.put("filler.possible", FillerStatementContext.CONTEXT_ALL);
        properties.put("filler.pattern", container.getPatternStatementClient());
        properties.put("filler.pattern.sprite", SPRITE_PATTERN);

        context.put_b("filler.invert", () -> container.addon.inverted);
        properties.put("filler.invert", IButtonBehaviour.TOGGLE);
        properties.put("filler.invert", container.addon.inverted);
        properties.put("filler.invert",
            (IButtonClickEventListener) (b, unusedKey) -> container.sendInverted(b.isButtonActive()));
    }

    /** <b>Porting note:</b> {@code GuiScreen#updateScreen()} (1.12.2) doesn't exist on modern {@code Screen}/
     * {@code AbstractContainerScreen} at all - the real per-frame tick hook on {@link GuiBC8} is {@link
     * #containerTick()} (which already calls {@code mainGui.tick()} via its own {@code super} call). */
    @Override
    protected void containerTick() {
        super.containerTick();
        SPRITE_PATTERN.delegate = container.getPatternStatementClient().get().getSprite();
    }
}
