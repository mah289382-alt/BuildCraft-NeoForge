package buildcraft.silicon.client;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

import buildcraft.silicon.item.ItemPluggableFacade;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadePhasedState;

/** <b>Porting note:</b> {@code net.minecraft.client.renderer.color.IItemColor} (a simple
 * {@code colorMultiplier(ItemStack, int): int} lambda, registered at runtime via
 * {@code RenderUtil.registerItemColour}) does not exist anywhere in this MC version - confirmed by reading the
 * real decompiled sources that item tinting was redesigned entirely around a {@code MapCodec}-based,
 * data-driven {@link ItemTintSource}: the item's model JSON references a tint-source id, and that id's
 * {@code MapCodec} is registered once via {@code RegisterColorHandlersEvent.ItemTintSources} (see
 * {@code BCSiliconModels}'s class javadoc, which deferred this exact redesign as part of the larger item-icon
 * baking gap). This class becomes the {@link ItemTintSource} implementation itself (a stateless singleton, like
 * vanilla's own {@code GrassColorSource}/{@code Constant}); wiring its {@link #MAP_CODEC} up via
 * {@code RegisterColorHandlersEvent.ItemTintSources#register(Identifier, MapCodec)} - and giving the facade
 * item's model JSON a {@code "tint_source"} entry referencing that id - is asset/registration work belonging to
 * that same already-flagged task, not repeated here.
 * <p>
 * {@code Block#getRegistryName()} -&gt; {@code BuiltInRegistries.BLOCK.getKey(block)} (established convention,
 * see {@code FacadeStateManager}). {@code Identifier#getResourceDomain()} -&gt; {@code getNamespace()}.
 * {@code BlockColors#getColor(BlockState, BlockGetter, BlockPos)} (the old "blend every tint layer down to one
 * int, given a -- here null -- world context" convenience method) no longer exists; modern
 * {@code BlockColors} only exposes the raw per-layer {@link BlockTintSource} list. Facade-eligible states are
 * always full opaque cubes with a normal render type (enforced by {@code FacadeStateManager
 * #isValidFacadeState}), which never have more than one tint layer, so this takes just the first layer (if any)
 * and calls its context-free {@link BlockTintSource#color(BlockState)} overload directly - the modern
 * equivalent of "give me a colour with no world/position available" that {@link BlockTintSource} now supports
 * natively, making the original's null-world try/catch-{@code NullPointerException} guard unnecessary
 * (there's no longer a method that could throw one for this). */
public final class FacadeItemColours implements ItemTintSource {
    public static final FacadeItemColours INSTANCE = new FacadeItemColours();
    public static final MapCodec<FacadeItemColours> MAP_CODEC = MapCodec.unit(INSTANCE);

    private FacadeItemColours() {
    }

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        FacadeInstance states = ItemPluggableFacade.getStates(stack);
        FacadePhasedState facadeState = states.getCurrentStateForStack();
        BlockState state = facadeState.stateInfo.state;

        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id != null && "wildnature".equals(id.getNamespace())) {
            // Fixes https://github.com/BuildCraft/BuildCraft/issues/4435
            // (Basically wildnature doesn't handle the null world+position correctly)
            // (But instead of throwing an NPE they pass invalid values to "ColourizerGrass")
            return -1;
        }

        BlockColors colors = Minecraft.getInstance().getBlockColors();
        BlockTintSource source = colors.getTintSource(state, 0);
        return source == null ? -1 : source.color(state);
    }

    @Override
    public MapCodec<FacadeItemColours> type() {
        return MAP_CODEC;
    }
}
