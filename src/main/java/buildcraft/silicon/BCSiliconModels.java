package buildcraft.silicon;

import net.minecraft.world.item.DyeColor;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;

import buildcraft.api.transport.pipe.PipeApiClient;
import buildcraft.api.transport.pipe.PipeApiClient.IClientRegistry;
import buildcraft.api.transport.pluggable.IPluggableStaticBaker;

import buildcraft.lib.BCLib;
import buildcraft.lib.client.model.ModelHolderVariable;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.model.plug.PlugBakerSimple;
import buildcraft.lib.expression.DefaultContexts;
import buildcraft.lib.expression.FunctionContext;
import buildcraft.lib.expression.node.value.NodeVariableBoolean;
import buildcraft.lib.expression.node.value.NodeVariableObject;
import buildcraft.lib.misc.data.ModelVariableData;

import buildcraft.silicon.client.model.ModelGateItem;
import buildcraft.silicon.client.model.key.KeyPlugFacade;
import buildcraft.silicon.client.model.key.KeyPlugGate;
import buildcraft.silicon.client.model.key.KeyPlugLens;
import buildcraft.silicon.client.model.key.KeyPlugLightSensor;
import buildcraft.silicon.client.model.key.KeyPlugPulsar;
import buildcraft.silicon.client.model.key.KeyPlugTimer;
import buildcraft.silicon.client.model.plug.ModelFacadeItem;
import buildcraft.silicon.client.model.plug.ModelLensItem;
import buildcraft.silicon.client.model.plug.PlugBakerFacade;
import buildcraft.silicon.client.model.plug.PlugBakerLens;
import buildcraft.silicon.client.model.plug.PlugGateBaker;
import buildcraft.silicon.client.render.PlugGateRenderer;
import buildcraft.silicon.client.render.PlugPulsarRenderer;
import buildcraft.silicon.client.render.RenderLaser;
import buildcraft.silicon.client.render.RenderProgrammingTable;
import buildcraft.silicon.gate.GateVariant;
import buildcraft.silicon.plug.PluggableGate;
import buildcraft.silicon.plug.PluggablePulsar;

/** <b>Porting note:</b> mirrors the already-ported {@code BCEnergyModels}. The per-tile/per-plug "live preview"
 * quad generation below ({@code getGateStaticQuads}/{@code getLensCutoutQuads}/etc, consumed by the pipe-plug
 * bakers/renderers registered in {@link #fmlInit}) was already valid modern code and is unchanged.
 * {@code ModelHolderStatic} (deprecated - "unused, duplicated code with ModelHolderVariable") is replaced by
 * {@link ModelHolderVariable} fed a trivial {@link FunctionContext} for the 3 models that never had any
 * tickable variables ({@code LIGHT_SENSOR}/{@code TIMER}/{@code PULSAR_STATIC}) - {@code getCutoutQuads()} works
 * identically either way. {@code ClientRegistry.bindTileEntitySpecialRenderer} -&gt; the modern
 * {@code EntityRenderersEvent.RegisterRenderers} pattern (matching {@code BCEnergyModels}/{@code
 * BCCoreModels}/{@code BCFactoryModels}), wired via {@link #register(IEventBus)} instead of the old
 * {@code fmlPreInit}/event-bus-self-registration.
 * <p>
 * <b>Dropped, not ported:</b> the entire custom item-model-baking system this file used
 * ({@code onModelBake(ModelBakeEvent)}/{@code putModel}/{@code IBakedModel}/{@code ModelPluggableItem} usage for
 * {@code ModelGateItem}/{@code ModelLensItem}/{@code ModelFacadeItem}/the 3 {@code plug_*#inventory} static
 * previews, plus {@code Minecraft.getRenderItem().getItemModelMesher().register(...)} for
 * {@code GateMeshDefinition}, plus {@code RenderUtil.registerItemColour}/{@code FacadeItemColours} for facade
 * tinting) - matches the exact same wall {@code BCEnergyModels} already hit and flagged separately: the modern
 * replacement needs {@code ModelEvent.ModifyBakingResult} plus a real {@code ItemModel} implementation per item,
 * and (confirmed by checking the real sources) item tinting has been redesigned entirely around a
 * {@code MapCodec}-based {@code ItemTintSource}/{@code RegisterColorHandlersEvent.ItemTintSources}, not a
 * simple {@code IItemColor} lambda any more ({@code net.minecraft.client.renderer.color.IItemColor}, which
 * {@code FacadeItemColours} still imports, doesn't exist anywhere in this MC version either). This is a large,
 * separate, visually-verifiable redesign spanning ~6 files - tracked as its own task rather than guessed at
 * here. */
public class BCSiliconModels {
    public static final ModelHolderVariable LIGHT_SENSOR;
    public static final ModelHolderVariable TIMER;

    public static final ModelHolderVariable GATE_STATIC;
    public static final ModelHolderVariable GATE_DYNAMIC;
    private static final ModelVariableData GATE_VAR_DATA_STATIC = new ModelVariableData();

    private static final ModelHolderVariable LENS, FILTER;
    private static final NodeVariableBoolean LENS_HAS_COLOUR;
    private static final NodeVariableObject<DyeColor> LENS_COLOUR;
    private static final NodeVariableObject<Direction> LENS_SIDE;

    public static final ModelHolderVariable PULSAR_STATIC;
    public static final ModelHolderVariable PULSAR_DYNAMIC;

    public static final IPluggableStaticBaker<KeyPlugPulsar> BAKER_PLUG_PULSAR;
    public static final IPluggableStaticBaker<KeyPlugTimer> BAKER_PLUG_TIMER;
    public static final IPluggableStaticBaker<KeyPlugLightSensor> BAKER_PLUG_LIGHT_SENSOR;

    static {
        LIGHT_SENSOR = getStaticModel("plugs/light_sensor");
        TIMER = getStaticModel("plugs/timer");
        GATE_STATIC = getModel("plugs/gate", PluggableGate.MODEL_FUNC_CTX_STATIC);
        GATE_DYNAMIC = getModel("plugs/gate_dynamic", PluggableGate.MODEL_FUNC_CTX_DYNAMIC);
        PULSAR_STATIC = getStaticModel("plugs/pulsar_static");
        PULSAR_DYNAMIC = getModel("plugs/pulsar_dynamic", PluggablePulsar.MODEL_FUNC_CTX);

        BAKER_PLUG_PULSAR = new PlugBakerSimple<>(PULSAR_STATIC::getCutoutQuads);
        BAKER_PLUG_TIMER = new PlugBakerSimple<>(TIMER::getCutoutQuads);
        BAKER_PLUG_LIGHT_SENSOR = new PlugBakerSimple<>(LIGHT_SENSOR::getCutoutQuads);

        {
            FunctionContext fnCtx = DefaultContexts.createWithAll();
            LENS_COLOUR = fnCtx.putVariableObject("colour", DyeColor.class);
            LENS_SIDE = fnCtx.putVariableObject("side", Direction.class);
            LENS_HAS_COLOUR = fnCtx.putVariableBoolean("has_colour");
            LENS = getModel("plugs/lens", fnCtx);
            FILTER = getModel("plugs/filter", fnCtx);
        }
    }

    /** No tickable variables - just a trivial context to satisfy {@link ModelHolderVariable}'s constructor,
     * replacing the deprecated {@code ModelHolderStatic}. */
    private static ModelHolderVariable getStaticModel(String str) {
        return new ModelHolderVariable("buildcraftsilicon:bcmodels/" + str + ".json", DefaultContexts.createWithAll());
    }

    private static ModelHolderVariable getModel(String str, FunctionContext fnCtx) {
        return new ModelHolderVariable("buildcraftsilicon:bcmodels/" + str + ".json", fnCtx);
    }

    /** Wire up this module's {@link net.minecraft.client.renderer.blockentity.BlockEntityRenderer} registrations
     * to the mod event bus - call once from {@code BCSilicon}'s constructor (matching the {@code BCEnergyModels}/
     * {@code BCCoreModels}/{@code BCFactoryModels} pattern). */
    public static void register(IEventBus modBus) {
        modBus.addListener(BCSiliconModels::onRegisterRenderers);
        modBus.addListener(BCSiliconModels::onRegisterItemModels);
        modBus.addListener(BCSiliconModels::onModelBake);
    }

    /** Porting note: wires up {@code ModelGateItem}/{@code ModelLensItem}/{@code ModelFacadeItem} - these were
     * already fully ported as real {@link net.minecraft.client.renderer.item.ItemModel} implementations (see
     * their own class javadocs), but their {@code Unbaked} {@code MapCodec} was never actually registered under
     * an {@link Identifier}, and no {@code items/*.json} ever referenced one - so the gate/lens/facade plug
     * items had no item-icon route at all. Registered here under the {@code buildcraft} namespace so
     * {@code assets/buildcraft/items/plug_gate.json} etc. can reference {@code "type": "buildcraft:gate"}. */

    private static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "gate"), ModelGateItem.Unbaked.MAP_CODEC);
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "lens"), ModelLensItem.Unbaked.MAP_CODEC);
        event.register(Identifier.fromNamespaceAndPath("buildcraft", "facade"), ModelFacadeItem.Unbaked.MAP_CODEC);
    }

    /** Porting note: these item models cache a {@code ModelItemSimple} per variant/state, keyed off baked
     * quads that reference live {@link net.minecraft.client.renderer.texture.TextureAtlasSprite}s - those
     * sprites are invalidated on every resource reload, so the caches must be cleared every time models are
     * rebaked, matching the existing {@code ModelHolderRegistry.onModelBake()} call in
     * {@code BCLibEventDist#modelBake} (can't be added there directly - {@code buildcraft.lib} can't depend on
     * this module's classes). */

    private static void onModelBake(ModelEvent.BakingCompleted event) {
        ModelGateItem.onModelBake();
        ModelLensItem.onModelBake();
        ModelFacadeItem.onModelBake();
    }


    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (BCSiliconBlocks.TILE_LASER.isBound()) {
            event.registerBlockEntityRenderer(BCSiliconBlocks.TILE_LASER.get(), ctx -> new RenderLaser());
        }
        // TILE_PROGRAMMING_TABLE is only populated if BCLib.DEV is set (see BCSiliconBlocks.preInit).
        if (BCLib.DEV && BCSiliconBlocks.TILE_PROGRAMMING_TABLE.isBound()) {
            event.registerBlockEntityRenderer(
                BCSiliconBlocks.TILE_PROGRAMMING_TABLE.get(), ctx -> new RenderProgrammingTable()
            );
        }
    }

    public static void fmlInit() {
        IClientRegistry pipeRegistryClient = PipeApiClient.registry;
        if (pipeRegistryClient != null) {
            pipeRegistryClient.registerBaker(KeyPlugGate.class, PlugGateBaker.INSTANCE);
            pipeRegistryClient.registerBaker(KeyPlugPulsar.class, BAKER_PLUG_PULSAR);
            pipeRegistryClient.registerBaker(KeyPlugLightSensor.class, BAKER_PLUG_LIGHT_SENSOR);
            pipeRegistryClient.registerBaker(KeyPlugTimer.class, BAKER_PLUG_TIMER);
            pipeRegistryClient.registerBaker(KeyPlugLens.class, PlugBakerLens.INSTANCE);
            pipeRegistryClient.registerBaker(KeyPlugFacade.class, PlugBakerFacade.INSTANCE);

            pipeRegistryClient.registerRenderer(PluggableGate.class, PlugGateRenderer.INSTANCE);
            pipeRegistryClient.registerRenderer(PluggablePulsar.class, PlugPulsarRenderer.INSTANCE);
        }
    }

    public static void fmlPostInit() {
    }

    public static MutableQuad[] getGateStaticQuads(Direction side, GateVariant variant) {
        PluggableGate.setClientModelVariables(side, variant);
        if (GATE_VAR_DATA_STATIC.hasNoNodes()) {
            GATE_VAR_DATA_STATIC.setNodes(GATE_STATIC.createTickableNodes());
        }
        GATE_VAR_DATA_STATIC.refresh();
        return GATE_STATIC.getCutoutQuads();
    }

    private static void setupLensVariables(ModelHolderVariable model, Direction side, DyeColor colour) {
        LENS_COLOUR.value = colour == null ? DyeColor.WHITE : colour;
        LENS_SIDE.value = side;
        LENS_HAS_COLOUR.value = colour != null;
        ModelVariableData varData = new ModelVariableData();
        varData.setNodes(model.createTickableNodes());
        varData.tick();
        varData.refresh();
    }

    public static MutableQuad[] getLensCutoutQuads(Direction side, DyeColor colour) {
        setupLensVariables(LENS, side, colour);
        return LENS.getCutoutQuads();
    }

    public static MutableQuad[] getLensTranslucentQuads(Direction side, DyeColor colour) {
        setupLensVariables(LENS, side, colour);
        return LENS.getTranslucentQuads();
    }

    public static MutableQuad[] getFilterCutoutQuads(Direction side, DyeColor colour) {
        setupLensVariables(FILTER, side, colour);
        return FILTER.getCutoutQuads();
    }

    public static MutableQuad[] getFilterTranslucentQuads(Direction side, DyeColor colour) {
        setupLensVariables(FILTER, side, colour);
        return FILTER.getTranslucentQuads();
    }
}
