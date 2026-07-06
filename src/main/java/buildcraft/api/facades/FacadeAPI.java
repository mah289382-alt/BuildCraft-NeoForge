package buildcraft.api.facades;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.fml.InterModComms;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code BlockState} → {@code BlockState}, {@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack}</li>
 *   <li>{@code CompoundTag} → {@code CompoundTag}</li>
 *   <li>{@code FMLInterModComms.sendMessage(modid, key, value)} → {@code InterModComms.sendTo(modid, key, () -> value)}</li>
 *   <li>{@code block.getRegistryName()} → {@code BuiltInRegistries.BLOCK.getKey(block)}</li>
 *   <li>{@code block.getMetaFromState(state)} no longer exists (blocks no longer have metadata variants); the
 *       custom-block-mapping NBT no longer writes a "block_meta" value (TODO once facades module is ported).</li>
 *   <li>{@code stack.serializeNBT()} → {@code stack.save(provider)}; TODO: needs a {@code HolderLookup.Provider}
 *       once the facades module is ported, for now this is stubbed to an empty tag.</li>
 * </ul>
 */
public final class FacadeAPI {
    public static final String IMC_MOD_TARGET = "buildcraftsilicon";
    public static final String IMC_FACADE_DISABLE = "facade_disable_block";
    public static final String IMC_FACADE_CUSTOM = "facade_custom_map_block_item";
    public static final String NBT_CUSTOM_BLOCK_REG_KEY = "block_registry_name";
    public static final String NBT_CUSTOM_BLOCK_META = "block_meta";
    public static final String NBT_CUSTOM_ITEM_STACK = "item_stack";

    public static IFacadeItem facadeItem;
    public static IFacadeRegistry registry;

    private FacadeAPI() {

    }

    public static void disableBlock(Block block) {
        InterModComms.sendTo(IMC_MOD_TARGET, IMC_FACADE_DISABLE, () -> BuiltInRegistries.BLOCK.getKey(block));
    }

    public static void mapStateToStack(BlockState state, ItemStack stack) {
        CompoundTag nbt = new CompoundTag();
        nbt.putString(NBT_CUSTOM_BLOCK_REG_KEY, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        // TODO: blocks no longer have a metadata value - the receiving end (buildcraftsilicon) needs to be
        // updated to identify the block variant via its BlockState properties instead.
        nbt.putInt(NBT_CUSTOM_BLOCK_META, 0);
        // TODO: serialize the ItemStack once a HolderLookup.Provider is available here.
        nbt.put(NBT_CUSTOM_ITEM_STACK, new CompoundTag());
        InterModComms.sendTo(IMC_MOD_TARGET, IMC_FACADE_CUSTOM, () -> nbt);
    }

    public static boolean isFacadeMessageId(String id) {
        return IMC_FACADE_CUSTOM.equals(id) //
            || IMC_FACADE_DISABLE.equals(id);
    }
}
