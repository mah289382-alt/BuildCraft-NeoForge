package buildcraft.transport.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.neoforged.neoforge.common.conditions.ICondition;

import buildcraft.api.enums.EnumEngineType;

import buildcraft.core.BCCoreBlocks;

/** <b>Porting note:</b> 1.12's {@code IConditionFactory}/{@code JsonContext} (a Gson-based "parse this recipe
 * JSON condition object" hook, registered by name via {@code CraftingHelper.register(String,
 * IConditionFactory)}) don't exist any more - confirmed the real modern recipe-condition system is {@code
 * net.neoforged.neoforge.common.conditions.ICondition}, a {@code Codec}/{@code MapCodec}-based interface
 * registered through {@code NeoForgeRegistries.CONDITION_SERIALIZERS} (a {@code DeferredRegister}-style
 * registry, the same convention used throughout this port for every other registry). This is now a real {@code
 * ICondition} record instead of an anonymous {@code BooleanSupplier} factory - {@code test(IContext)} replaces
 * the old {@code parse(JsonContext, JsonObject)}'s returned supplier, and {@code engineType} is read directly
 * off the record (decoded by {@code CODEC}) instead of pulled out of a raw {@code JsonObject} by hand.
 * {@code BCCoreBlocks.engine} is a {@code DeferredBlock<BlockEngine_BC8>} now, so reaching its own {@code
 * isRegistered(EnumEngineType)} (confirmed via {@code BlockEngineBase_BC8}'s real declaration) needs an
 * explicit {@code .get()} first.
 * <p>
 * <b>Not wired up:</b> this class has no other reference anywhere in the codebase (confirmed - it was never
 * registered via {@code CraftingHelper.register(...)} even in the original 1.12 source, and no recipe JSON in
 * this project references an "engine_registered" condition), so there is no real {@code DeferredRegister}
 * registration call site to add here either - left as a standalone, correctly-typed {@code ICondition}
 * implementation ready to be registered (e.g. from {@code BCTransport}'s constructor via a {@code
 * DeferredRegister<MapCodec<? extends ICondition>>}) if/when an actual recipe JSON needs to consume it. */
public record EngineRegisteredFactory(EnumEngineType engineType) implements ICondition {
    /** {@code EnumEngineType} has no pre-built {@code Codec} of its own (confirmed by reading its declaration
     * directly) - built here the same way the original 1.12 {@code IConditionFactory} read it: a plain
     * {@code valueOf}/{@code name()} string round-trip. */
    private static final Codec<EnumEngineType> ENGINE_TYPE_CODEC =
        Codec.STRING.xmap(EnumEngineType::valueOf, Enum::name);

    public static final MapCodec<EngineRegisteredFactory> CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(ENGINE_TYPE_CODEC.fieldOf("engineType").forGetter(EngineRegisteredFactory::engineType))
            .apply(i, EngineRegisteredFactory::new)
    );

    @Override
    public boolean test(IContext context) {
        return BCCoreBlocks.engine.get().isRegistered(engineType);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
