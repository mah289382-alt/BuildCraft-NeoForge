package buildcraft.factory.client.model;

import java.util.ArrayList;
import java.util.List;

import com.google.common.collect.ImmutableList;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.RandomSource;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.client.model.ModelItemSimple;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.api.NodeType;
import buildcraft.lib.expression.api.NodeTypes;
import buildcraft.lib.expression.node.value.NodeVariableBoolean;
import buildcraft.lib.expression.node.value.NodeVariableObject;

import buildcraft.factory.BCFactoryModels;
import buildcraft.factory.block.BlockHeatExchange;
import buildcraft.factory.block.BlockHeatExchange.EnumExchangePart;

public class ModelHeatExchange extends ModelItemSimple {

    public static final NodeType<EnumExchangePart> TYPE_EXCHANGE_PART;

    public static final FunctionContext FUNCTION_CONTEXT;

    public static final NodeVariableBoolean VAR_CONNECTED_LEFT;
    public static final NodeVariableBoolean VAR_CONNECTED_RIGHT;
    public static final NodeVariableBoolean VAR_CONNECTED_UP;
    public static final NodeVariableBoolean VAR_CONNECTED_DOWN;
    public static final NodeVariableObject<EnumExchangePart> VAR_PART;
    public static final NodeVariableObject<Direction> VAR_DIRECTION;

    static {
        TYPE_EXCHANGE_PART = new NodeType<>("HeatExchangePart", EnumExchangePart.MIDDLE);
        NodeTypes.addType(TYPE_EXCHANGE_PART);
        for (EnumExchangePart part : EnumExchangePart.values()) {
            TYPE_EXCHANGE_PART.putConstant(part.getSerializedName(), part);
        }
        FUNCTION_CONTEXT = new FunctionContext("heat_exchange", DefaultContexts.createWithAll(), TYPE_EXCHANGE_PART);
        VAR_CONNECTED_LEFT = FUNCTION_CONTEXT.putVariableBoolean("connected_left");
        VAR_CONNECTED_RIGHT = FUNCTION_CONTEXT.putVariableBoolean("connected_right");
        VAR_CONNECTED_UP = FUNCTION_CONTEXT.putVariableBoolean("connected_up");
        VAR_CONNECTED_DOWN = FUNCTION_CONTEXT.putVariableBoolean("connected_down");
        VAR_PART = FUNCTION_CONTEXT.putVariableObject("part", EnumExchangePart.class);
        VAR_DIRECTION = FUNCTION_CONTEXT.putVariableObject("direction", Direction.class);
    }

    private final TextureAtlasSprite particle;
    private final List<List<BakedQuad>> cache = new ArrayList<>();

    public ModelHeatExchange() {
        // Porting note: ModelItemSimple's constructor requires a non-empty quad list (it derives the item's
        // particle/icon material from the first quad) - pass the static geometry's own baked-item quads as
        // this model's "item" representation, rather than an empty list that would always throw.
        super(buildItemQuads(), TRANSFORM_BLOCK, false);

        VAR_CONNECTED_DOWN.value = false;
        VAR_CONNECTED_UP.value = false;
        VAR_CONNECTED_LEFT.value = false;
        VAR_CONNECTED_RIGHT.value = false;
        VAR_PART.value = EnumExchangePart.MIDDLE;
        VAR_DIRECTION.value = Direction.NORTH;

        if (BCFactoryModels.HEAT_EXCHANGE_STATIC.getCutoutQuads().length == 0) {
            particle = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).missingSprite();
        } else {
            particle = BCFactoryModels.HEAT_EXCHANGE_STATIC.getCutoutQuads()[0].getSprite();
        }

        for (int i = 0; i < 4 * 8 * 3; i++) {
            boolean connectedUpDown = (i & 4) == 4;
            EnumExchangePart part = EnumExchangePart.values()[i / (8 * 4)];
            VAR_CONNECTED_LEFT.value = (i & 1) == 1;
            VAR_CONNECTED_RIGHT.value = (i & 2) == 2;
            VAR_CONNECTED_UP.value = connectedUpDown && part == EnumExchangePart.END;
            VAR_CONNECTED_DOWN.value = connectedUpDown && part == EnumExchangePart.START;
            VAR_PART.value = part;
            VAR_DIRECTION.value = Direction.from2DDataValue((i / 8) & 3);
            List<BakedQuad> quads = new ArrayList<>();

            for (MutableQuad quad : BCFactoryModels.HEAT_EXCHANGE_STATIC.getCutoutQuads()) {
                quad.multShade();
                quads.add(quad.toBakedBlock());
            }

            cache.add(quads);
        }
    }

    private static List<BakedQuad> buildItemQuads() {
        List<BakedQuad> quads = new ArrayList<>();
        for (MutableQuad quad : BCFactoryModels.HEAT_EXCHANGE_STATIC.getCutoutQuads()) {
            quads.add(quad.toBakedItem());
        }
        return quads;
    }

    // Porting note: these aren't ItemModel overrides any more (the old IBakedModel#getQuads/getParticleTexture
    // per-blockstate quad lookup has no equivalent there - see ItemModel's javadoc). They're not dead, though:
    // toBlockStateModel(BlockState) below (called from BCFactoryModels#onModelBake) is what actually wires
    // this per-blockstate quad cache into the modern block rendering pipeline.
    public TextureAtlasSprite getParticleTexture() {
        return particle;
    }

    public List<BakedQuad> getQuads(BlockState state, Direction side, long unusedRand) {
        if (side != null) {
            return ImmutableList.of();
        }
        return cache.get(getIndexOf(state));
    }

    private static int getIndexOf(BlockState state) {
        return (state.getValue(BlockHeatExchange.PROP_CONNECTED_LEFT) ? 1 : 0)//
            | (state.getValue(BlockHeatExchange.PROP_CONNECTED_RIGHT) ? 2 : 0)//
            | (state.getValue(BlockHeatExchange.PROP_CONNECTED_Y) ? 4 : 0)//
            | (state.getValue(BlockBCBase_Neptune.PROP_FACING).get2DDataValue() * 8)//
            | (state.getValue(BlockHeatExchange.PROP_PART).ordinal() * 8 * 4)//
        ;
    }

    /** Builds the modern {@link BlockStateModel} for one specific real {@link BlockState} of {@link
     * BlockHeatExchange} - intended to be called once per possible state, from {@code
     * BCFactoryModels#onModelBake}, injecting the result straight into {@code
     * ModelEvent.ModifyBakingResult#getBakingResult()}'s {@code blockStateModels()} map (the modern equivalent
     * of 1.12's {@code event.getModelRegistry().putObject(...)} - see that method's own porting note). */
    public BlockStateModel toBlockStateModel(BlockState state) {
        List<BakedQuad> quads = getQuads(state, null, 0);
        Material.Baked particleMaterial = new Material.Baked(getParticleTexture(), false);
        return new HeatExchangeBlockStateModel(quads, particleMaterial);
    }

    private record HeatExchangePart(List<BakedQuad> quads, Material.Baked particleMaterial) implements BlockStateModelPart {
        @SuppressWarnings("NullableProblems")
        @Override
        public List<BakedQuad> getQuads(Direction direction) {
            // Matches the old IBakedModel#getQuads(state, side, rand) behaviour above: quads are only returned
            // for the "general" (non-face-specific) query, matching the part not being split per-face.
            return direction == null ? quads : ImmutableList.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public int materialFlags() {
            return 0;
        }
    }

    private record HeatExchangeBlockStateModel(List<BakedQuad> quads, Material.Baked particleMaterial) implements BlockStateModel {
        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
            output.add(new HeatExchangePart(quads, particleMaterial));
        }

        @Override
        public int materialFlags() {
            return 0;
        }
    }
}
