package buildcraft.lib.gui.json;

import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.GsonHelper;

import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.api.IExpressionNode.INodeBoolean;
import buildcraft.lib.gui.GuiStack;
import buildcraft.lib.gui.IGuiElement;
import buildcraft.lib.gui.ISimpleDrawable;
import buildcraft.lib.gui.elem.GuiElementDrawable;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;

public class ElementTypeDrawnStack extends ElementType {
    public static final String NAME = "buildcraftlib:drawable/stack";
    public static final ElementTypeDrawnStack INSTANCE = new ElementTypeDrawnStack();

    private ElementTypeDrawnStack() {
        super(NAME);
    }

    @Override
    protected IGuiElement deserialize0(BuildCraftJsonGui gui, IGuiPosition parent, JsonGuiInfo info, JsonGuiElement json) {
        FunctionContext ctx = createContext(json);
        IGuiPosition pos = resolvePosition(json, "pos", parent, ctx);

        INodeBoolean visible = getEquationBool(json, "visible", ctx, true);
        boolean foreground = resolveEquationBool(json, "foreground", ctx, false);

        // Porting note: GsonHelper#getItem(JsonObject, String) (returning a plain Item) is gone - the modern
        // equivalent is getAsItem(JsonObject, String), returning a Holder<Item> instead. The "meta" field read
        // here doesn't have anywhere to go any more either: 1.12's ItemStack(Item, int count, int meta)
        // constructor (subtype/damage-value addressing) doesn't exist - metadata-based item variants were
        // eliminated in favour of separate registered Items per variant, with no single generic "give me
        // variant N of this item" constructor left to call. Any json gui definition relying on "meta" here to
        // pick a subtype needs to reference the correct variant's own Item id directly instead.
        Holder<Item> item = GsonHelper.getAsItem(json.json, "id");
        ItemStack stack = new ItemStack(item, 1);

        ISimpleDrawable icon = new GuiStack(stack);
        IGuiArea area = IGuiArea.create(pos, 16, 16);
        return new GuiElementDrawable(gui, area, icon, foreground, visible);
    }
}
