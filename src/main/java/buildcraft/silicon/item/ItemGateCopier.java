package buildcraft.silicon.item;

import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b> {@code setMaxStackSize(1)} (1.12, post-construction setter) -&gt; passed as
 * {@code Item.Properties.stacksTo(1)} via {@code ItemBC_Neptune}'s {@code Properties}-accepting constructor
 * instead. {@code addModelVariants} (per-metadata baked-model selection) has no replacement - same conclusion
 * already reached for the sibling {@code ItemRedstoneChipset} - giving the "has copied data" state a distinct
 * appearance now needs a custom {@code ItemModel} mechanism, asset/rendering work outside this fix's scope.
 * {@code addInformation(ItemStack, Level, List<String>, TooltipFlag)} -&gt; vanilla's modern
 * {@code appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)},
 * matching the pattern already established by {@code ItemList_BC8}. {@code Player#isSneaking()} -&gt;
 * {@code isShiftKeyDown()}. {@code getMetadata(ItemStack)} wasn't actually overriding anything real even in
 * 1.12 here - it's BC's own helper, just stripped of the stale {@code @Override} and renamed to
 * {@code hasCopiedData} to avoid implying a metadata concept that no longer exists. */
public class ItemGateCopier extends ItemBC_Neptune {
    private static final String NBT_DATA = "gate_data";

    public ItemGateCopier(String id) {
        super(id, new Item.Properties().stacksTo(1));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
        TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, builder, flag);
        if (hasCopiedData(stack)) {
            builder.accept(Component.literal(LocaleUtil.localize("buildcraft.item.nonclean.usage")));
        }
    }

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (world.isClientSide()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            return clearData(StackUtil.asNonNull(stack));
        }
        return InteractionResult.PASS;
    }

    private InteractionResult clearData(@Nonnull ItemStack stack) {
        if (!hasCopiedData(stack)) {
            return InteractionResult.PASS;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, nbt -> nbt.remove(NBT_DATA));
        return InteractionResult.SUCCESS;
    }

    private boolean hasCopiedData(ItemStack stack) {
        return getCopiedGateData(stack) != null;
    }

    public static CompoundTag getCopiedGateData(ItemStack stack) {
        return NBTUtilBC.getItemData(stack).getCompound(NBT_DATA).orElse(null);
    }

    public static void setCopiedGateData(ItemStack stack, CompoundTag nbt) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(NBT_DATA, nbt));
    }
}
