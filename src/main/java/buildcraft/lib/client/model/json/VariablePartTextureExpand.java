package buildcraft.lib.client.model.json;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Vector3f;

import com.google.gson.JsonObject;

import net.minecraft.core.Direction;

import buildcraft.api.core.BCLog;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.model.json.JsonVariableModel.ITextureGetter;
import buildcraft.lib.client.model.json.VariablePartCuboidBase.VariableFaceData;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.api.IExpressionNode.INodeBoolean;
import buildcraft.lib.expression.api.IExpressionNode.INodeDouble;
import buildcraft.lib.expression.api.IExpressionNode.INodeLong;
import buildcraft.lib.expression.api.IExpressionNode.INodeObject;
import buildcraft.lib.expression.node.value.NodeConstantBoolean;
import buildcraft.lib.expression.node.value.NodeConstantLong;
import buildcraft.lib.misc.RenderUtil;

public class VariablePartTextureExpand extends JsonVariableModelPart {
    public final INodeDouble[] from;
    public final INodeDouble[] to;
    public final INodeBoolean visible;
    public final INodeBoolean shade;
    public final INodeLong light;
    public final INodeLong colour;
    public final INodeObject<String> face;
    public final JsonVariableFaceUV faceUv;
    private final Set<String> invalidFaceStrings = new HashSet<>();

    public VariablePartTextureExpand(JsonObject obj, FunctionContext fnCtx) {
        from = readVariablePosition(obj, "from", fnCtx);
        to = readVariablePosition(obj, "to", fnCtx);
        shade = obj.has("shade") ? readVariableBoolean(obj, "shade", fnCtx) : NodeConstantBoolean.TRUE;
        visible = obj.has("visible") ? readVariableBoolean(obj, "visible", fnCtx) : NodeConstantBoolean.TRUE;
        light = obj.has("light") ? readVariableLong(obj, "light", fnCtx) : new NodeConstantLong(0);
        colour = obj.has("colour") ? readVariableLong(obj, "colour", fnCtx) : new NodeConstantLong(-1);
        face = readVariableString(obj, "face", fnCtx);
        faceUv = new JsonVariableFaceUV(obj, fnCtx);
    }

    @Override
    public void addQuads(List<MutableQuad> addTo, ITextureGetter spriteLookup) {
        if (visible.evaluate()) {
            float[] f = bakePosition(from);
            float[] t = bakePosition(to);
            float[] size = { t[0] - f[0], t[1] - f[1], t[2], f[2] };
            boolean s = shade.evaluate();
            int l = (int) (light.evaluate() & 15);
            int rgba = RenderUtil.swapARGBforABGR((int) colour.evaluate());

            VariableFaceData data = faceUv.evaluate(spriteLookup);
            // Porting note: 1.12's net.minecraftforge.client.model.ItemLayerModel (Forge's "extrude a flat
            // texture into a thin double-sided quad pair" helper - the same geometry vanilla flat items use
            // internally) no longer exists. Its modern successor,
            // net.minecraft.client.resources.model.cuboid.ItemModelGenerator, needs a full ModelBaker baking
            // context we don't have here - there's no "just give me quads for this runtime sprite" shortcut
            // anymore. Built the same south+north quad pair directly with ModelUtil.createFace instead (the
            // same helper JsonQuad/VariablePartCuboidBase already use in this package), matching
            // ItemLayerModel's exact MIN_Z=7.5/MAX_Z=8.5 (out of 16) depth convention that the transform
            // pipeline below expects. This also finally honours the long-standing "Use the UV data!" TODO,
            // since createFace takes data.uvs directly instead of ignoring it.
            Vector3f center = new Vector3f(0.5f, 0.5f, 0.5f);
            Vector3f radius = new Vector3f(0.5f, 0.5f, 0.5f / 16f);
            List<MutableQuad> generated = new ArrayList<>(2);
            generated.add(ModelUtil.createFace(Direction.SOUTH, center, radius, data.uvs));
            generated.add(ModelUtil.createFace(Direction.NORTH, center, radius, data.uvs));
            for (MutableQuad mut : generated) {
                mut.translated(0, 0, -(7.5 / 16.0));
                mut.scaled(1, 1, 16);
                mut.rotate(Direction.SOUTH, evaluateFace(this.face), 0.5f, 0.5f, 0.5f);
                mut.scalef(size[0], size[1], size[2]);
                mut.translated(f[0], f[1], f[2]);
                mut.setCalculatedNormal();
                mut.setShade(s);
                mut.lighti(l, 0);
                mut.colouri(rgba);
                mut.texFromSprite(data.sprite);
                mut.setSprite(data.sprite);
                addTo.add(mut);
            }
        }
    }

    private Direction evaluateFace(INodeObject<String> node) {
        String s = node.evaluate();
        Direction side = Direction.byName(s);
        if (side == null) {
            if (invalidFaceStrings.add(s)) {
                BCLog.logger.warn("Invalid facing '{}' from expression '{}'", s, node);
            }
            return Direction.UP;
        } else {
            return side;
        }
    }
}
