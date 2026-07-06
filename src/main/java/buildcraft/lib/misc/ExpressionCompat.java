package buildcraft.lib.misc;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.DyeColor;

import buildcraft.api.enums.EnumPowerStage;
import buildcraft.api.tiles.IControllable;

import buildcraft.lib.BCLib;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.api.IExpressionNode.INodeDouble;
import buildcraft.lib.expression.api.NodeType;
import buildcraft.lib.expression.api.NodeTypes;
import buildcraft.lib.gui.pos.GuiRectangle;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;
import buildcraft.lib.gui.pos.PositionAbsolute;

/**
 * A special class dedicated to adding support to minecraft-specific types to "buildcraft.lib.expression". This isn't
 * part of that package as then we can safely distribute it separately.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code DyeColor} → {@code net.minecraft.world.item.DyeColor}</li>
 *   <li>{@code Direction} → {@code net.minecraft.core.Direction}</li>
 *   <li>{@code Direction.Axis} → {@code net.minecraft.core.Direction.Axis}</li>
 *   <li>{@code Direction.values()} → {@code Direction.values()} (same)</li>
 *   <li>{@code Direction::getName} → {@code Direction::getName} (same method exists)</li>
 *   <li>{@code DyeColor::getName} → {@code DyeColor::getName} (still present)</li>
 *   <li>{@code DyeColor.values()} → {@code DyeColor.values()} (same)</li>
 * </ul>
 */
public class ExpressionCompat {

    public static final FunctionContext RENDERING = DefaultContexts.RENDERING;

    // Minecraft Types
    public static final NodeType<Axis> ENUM_AXIS;
    public static final NodeType<Direction> ENUM_FACING;
    public static final NodeType<DyeColor> ENUM_DYE_COLOUR;

    // BuildCraft API types
    public static final NodeType<EnumPowerStage> ENUM_POWER_STAGE;
    public static final NodeType<IControllable.Mode> ENUM_CONTROL_MODE;

    // BuildCraft Lib types
    public static final NodeType<IGuiPosition> GUI_POSITION;
    public static final NodeType<IGuiArea> GUI_AREA;

    static {
        ENUM_AXIS = new NodeType<>("Axis", Axis.X);
        NodeTypes.addType("Axis", ENUM_AXIS);
        for (Axis a : Axis.values()) {
            ENUM_AXIS.putConstant("" + a, a);
        }

        ENUM_FACING = new NodeType<>("Facing", Direction.UP);
        NodeTypes.addType("Facing", ENUM_FACING);
        ENUM_FACING.put_t_t("getOpposite", Direction::getOpposite);
        ENUM_FACING.put_t_o("getAxis", Axis.class, Direction::getAxis);
        ENUM_FACING.put_t_o("(string)", String.class, Direction::getName);
        for (Direction f : Direction.values()) {
            ENUM_FACING.putConstant("" + f, f);
        }

        ENUM_DYE_COLOUR = new NodeType<>("Dye Colour", DyeColor.WHITE);
        NodeTypes.addType("DyeColor", ENUM_DYE_COLOUR);
        NodeTypes.addType("DyeColour", ENUM_DYE_COLOUR);
        // Porting note: the 0xFF_00_00_00 alpha mask must be a long literal (note the L suffix) - as a plain int
        // literal its sign bit is set, so widening the OR'd result to the long this lambda must return would
        // sign-extend it to 0xFFFFFFFFxx_xx_xx_xx instead of the intended 0x00000000FF_xx_xx_xx.
        ENUM_DYE_COLOUR.put_t_l("to_argb", c -> 0xFF_00_00_00L | ColourUtil.getLightHex(c));
        ENUM_DYE_COLOUR.put_t_o("(string)", String.class, DyeColor::getName);
        for (DyeColor c : DyeColor.values()) {
            ENUM_DYE_COLOUR.putConstant("" + c, c);
        }

        ENUM_POWER_STAGE = new NodeType<>("Engine Power Stage", EnumPowerStage.BLUE);
        NodeTypes.addType("EnginePowerStage", ENUM_POWER_STAGE);
        // Porting note: EnumPowerStage#getName() doesn't exist - renamed to getSerializedName() (see its own
        // porting note).
        ENUM_POWER_STAGE.put_t_o("(string)", String.class, EnumPowerStage::getSerializedName);
        for (EnumPowerStage stage : EnumPowerStage.VALUES) {
            // Porting note: model JSON expressions (e.g. engine_base.json's "stage == overheat") reference these
            // constants in lowercase - "" + stage used Java's default Enum#toString() (uppercase, e.g. "OVERHEAT"),
            // which never matched, throwing "Unknown variable 'overheat'" for every engine model. Use the same
            // lowercase getModelName()/getSerializedName() the JSON itself was written against.
            ENUM_POWER_STAGE.putConstant(stage.getModelName(), stage);
        }

        try {
            // Porting note: merely referencing the ON constant here (rather than calling .name() on it, whose
            // result was never used) is what actually triggers field resolution and would throw
            // NoSuchFieldError if it were ever removed/renamed - the .name() call added nothing.
            @SuppressWarnings("unused")
            IControllable.Mode unused = IControllable.Mode.ON;
        } catch (NoSuchFieldError e) {
            throw BCLib.throwBadClass(e, IControllable.Mode.class);
        }
        ENUM_CONTROL_MODE = new NodeType<>("Controllable Mode", IControllable.Mode.class, IControllable.Mode.ON);
        NodeTypes.addType("ControlMode", ENUM_CONTROL_MODE);
        ENUM_CONTROL_MODE.put_t_o("(string)", String.class, e -> e.lowerCaseName);
        for (IControllable.Mode mode : IControllable.Mode.VALUES) {
            ENUM_CONTROL_MODE.putConstant("" + mode, mode);
        }

        GUI_POSITION = new NodeType<>("Gui Position", IGuiPosition.class, new PositionAbsolute(0, 0));
        GUI_AREA = new NodeType<>("Gui Area", IGuiArea.class, new GuiRectangle(0, 0));
        NodeTypes.addType("GuiPosition", GUI_POSITION);
        NodeTypes.addType("GuiArea", GUI_AREA);

        GUI_POSITION.put_oo_t("pos", INodeDouble.class, INodeDouble.class, IGuiPosition::create);
        GUI_POSITION.put_tt_t("+", IGuiPosition::offset);
        GUI_POSITION.put_tt_t("-", (a, b) -> a.offset(() -> -b.getX(), () -> -b.getY()));
        GUI_POSITION.put_too_t("offset", INodeDouble.class, INodeDouble.class, IGuiPosition::offset);

        GUI_AREA.put_oo_t("area", INodeDouble.class, INodeDouble.class, IGuiArea::create);
        GUI_AREA.put_oooo_t("area", INodeDouble.class, INodeDouble.class, INodeDouble.class, INodeDouble.class,
            IGuiArea::create);
        GUI_AREA.put_to_t("+", IGuiPosition.class, IGuiArea::offset);
        GUI_AREA.put_ot_t("+", IGuiPosition.class, (b, a) -> a.offset(b));
        GUI_AREA.put_to_t("offset", IGuiPosition.class, IGuiArea::offset);
        GUI_AREA.put_too_t("offset", INodeDouble.class, INodeDouble.class, IGuiArea::offset);
        GUI_AREA.put_to_t("expand", INodeDouble.class, IGuiArea::expand);
        GUI_AREA.put_too_t("expand", INodeDouble.class, INodeDouble.class, IGuiArea::expand);
        GUI_AREA.put_too_t("resize", INodeDouble.class, INodeDouble.class, IGuiArea::resize);

        RENDERING.put_s_l("convertColourToAbgr", ExpressionCompat::convertColourToAbgr);
        RENDERING.put_s_l("convertColourToArgb", ExpressionCompat::convertColourToArgb);
    }

    public static void setup() {
        // Just to call the above static initializer
    }

    // Porting note: every 0xFF_..._FF/0xFF_00_00_00 mask below needs the L suffix - as plain int literals their
    // sign bit is set, so widening the result to the long this method returns would sign-extend them to
    // 0xFFFFFFFFxx_xx_xx_xx instead of the intended 0x00000000FF_xx_xx_xx.
    private static long convertColourToAbgr(String c) {
        DyeColor colour = ColourUtil.parseColourOrNull(c);
        if (colour == null) return 0xFF_FF_FF_FFL;
        return 0xFF_00_00_00L | ColourUtil.swapArgbToAbgr(ColourUtil.getLightHex(colour));
    }

    private static long convertColourToArgb(String c) {
        DyeColor colour = ColourUtil.parseColourOrNull(c);
        if (colour == null) return 0xFF_FF_FF_FFL;
        return 0xFF_00_00_00L | ColourUtil.getLightHex(colour);
    }
}
