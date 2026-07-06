package buildcraft.lib.gui.json;

import java.io.IOException;
import java.io.InputStreamReader;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.resources.Identifier;

import buildcraft.api.core.BCLog;
import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.model.ResourceLoaderContext;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.GenericExpressionCompiler;
import buildcraft.lib.expression.api.InvalidExpressionException;
import buildcraft.lib.expression.node.value.NodeVariableDouble;
import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.IContainingElement;
import buildcraft.lib.gui.IGuiElement;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;
import buildcraft.lib.misc.collect.TypedKeyMap;
import buildcraft.lib.misc.data.ModelVariableData;

/** A GUI that is defined (mostly) in a json file. Note that callers generally have to add {@link Slot}'s,
 * {@link ISprite}'s and configure buttons in code - currently this only allows for completely defining simple elements
 * via json, more complex ones must be implemented in code. */
public class BuildCraftJsonGui extends BuildCraftGui {

    public final Identifier jsonGuiDefinition;

    public final TypedKeyMap<String, Object> properties = TypedKeyMap.createHierachy();
    public final FunctionContext context = DefaultContexts.createWithAll();
    final ModelVariableData varData = new ModelVariableData();
    private final NodeVariableDouble time;
    private int timeOpen;

    private int sizeX, sizeY;

    {
        context.putConstant("gui.mouse", IGuiPosition.class, mouse);
        context.putConstant("gui.area", IGuiArea.class, rootElement);
        context.putConstant("gui.pos", IGuiPosition.class, rootElement);
        time = context.putVariableDouble("time");
    }

    public BuildCraftJsonGui(Screen gui, Identifier jsonGuiDefinition) {
        super(gui);
        this.jsonGuiDefinition = jsonGuiDefinition;
    }

    public BuildCraftJsonGui(Screen gui, IGuiArea rootElement, Identifier jsonGuiDefinition) {
        super(gui, rootElement);
        this.jsonGuiDefinition = jsonGuiDefinition;
    }

    /** Reads just the {@code size} array out of a json gui definition, without needing a constructed {@link
     * Screen} at all.
     * <p>
     * <b>Porting note:</b> the 1.12.2 {@code GuiContainer} had plain mutable {@code xSize}/{@code ySize} fields,
     * so the old pattern was: construct the screen at a placeholder size, call {@link #load()}, then overwrite
     * {@code xSize}/{@code ySize} with {@link #getSizeX}/{@link #getSizeY} once the real size was known. The
     * modern {@code AbstractContainerScreen#imageWidth}/{@code imageHeight} are {@code final} - they can only be
     * set once, in the constructor, which runs *before* any {@code BuildCraftJsonGui} can be constructed (it
     * needs {@code this} as its {@code Screen}). So the real size has to be known *before* the screen
     * constructor runs instead - this reads the json a first time, just for {@code size}, so callers can pass
     * the result into {@code GuiBC8}'s constructor; the real {@link #load()} (called afterwards, once the
     * screen exists) parses the json again for everything else. Parsing twice is wasteful but harmless - this
     * only runs once per GUI open, not per frame. */
    public static int[] peekSize(Identifier jsonGuiDefinition) {
        ResourceLoaderContext loadHistory = new ResourceLoaderContext();
        try (InputStreamReader reader = loadHistory.startLoading(jsonGuiDefinition)) {
            JsonObject obj = new Gson().fromJson(reader, JsonObject.class);
            FunctionContext context = DefaultContexts.createWithAll();
            JsonGuiInfo info = new JsonGuiInfo(obj, context, loadHistory);
            int sizeX = (int) GenericExpressionCompiler.compileExpressionLong(info.sizeX, context).evaluate();
            int sizeY = (int) GenericExpressionCompiler.compileExpressionLong(info.sizeY, context).evaluate();
            return new int[] { sizeX, sizeY };
        } catch (InvalidExpressionException iee) {
            throw new JsonSyntaxException("Failed to resolve the size of " + jsonGuiDefinition, iee);
        } catch (IOException e) {
            throw new Error(e);
        } finally {
            loadHistory.finishLoading();
        }
    }

    public final void load() {
        ResourceLoaderContext loadHistory = new ResourceLoaderContext();
        try (InputStreamReader reader = loadHistory.startLoading(jsonGuiDefinition)) {
            JsonObject obj = new Gson().fromJson(reader, JsonObject.class);
            JsonGuiInfo info = new JsonGuiInfo(obj, context, loadHistory);
            sizeX = (int) GenericExpressionCompiler.compileExpressionLong(info.sizeX, context).evaluate();
            sizeY = (int) GenericExpressionCompiler.compileExpressionLong(info.sizeY, context).evaluate();
            varData.setNodes(info.createTickableNodes());

            for (JsonGuiElement elem : info.elements) {
                String typeName = elem.properties.get("type");
                ElementType type = JsonGuiTypeRegistry.TYPES.get(typeName);
                if (type == null) {
                    BCLog.logger.warn("Unknown type " + typeName);
                } else {
                    IGuiElement e = type.deserialize(this, rootElement, info, elem);
                    String parent = elem.properties.get("parent");
                    IContainingElement p = properties.get("custom." + parent, IContainingElement.class);
                    properties.put("custom." + elem.name, e);
                    if (p == null) {
                        shownElements.add(e);
                    } else {
                        p.getChildElements().add(e);
                        p.calculateSizes();
                    }
                }
            }
        } catch (InvalidExpressionException iee) {
            throw new JsonSyntaxException("Failed to resolve the size of " + jsonGuiDefinition, iee);
        } catch (IOException e) {
            throw new Error(e);
        }
        loadHistory.finishLoading();
    }

    public int getSizeX() {
        return sizeX;
    }

    public int getSizeY() {
        return sizeY;
    }

    @Override
    public void tick() {
        super.tick();
        timeOpen++;
        varData.tick();
    }

    @Override
    public void drawBackgroundLayer(
        GuiGraphicsExtractor graphics, float partialTicks, int mouseX, int mouseY, Runnable backgroundRenderer
    ) {
        time.value = timeOpen + partialTicks;
        varData.refresh();
        super.drawBackgroundLayer(graphics, partialTicks, mouseX, mouseY, backgroundRenderer);
    }
}
