package buildcraft.core.item;

import java.util.function.Consumer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.material.Fluid;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import buildcraft.api.core.IFluidFilter;
import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.api.items.IItemFluidShard;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.misc.CapUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.StackUtil;

/** <b>Porting note:</b>
 * <ul>
 *   <li>{@code setHasSubtypes}/metadata, {@code initCapabilities(ItemStack, CompoundTag)} (the old Forge 1.12
 *       per-stack capability-provider hook) - removed, no real {@code Item}-level replacement exists; capability
 *       dispatch for item stacks is deferred mod-wide (see {@code net.minecraftforge.common.capabilities.Capability}'s
 *       porting note) - {@link #createFluidHandler(ItemStack)} is kept as a plain factory method other code can call
 *       directly until that wiring lands.</li>
 *   <li>{@code IFluidTankProperties}/{@code FluidTankProperties} - removed entirely; modern {@code IFluidHandler} is
 *       queried per-tank-index directly ({@code getTanks}/{@code getFluidInTank}/{@code getTankCapacity}/
 *       {@code isFluidValid}), with {@code FluidAction} replacing the old {@code boolean doFill/doDrain}.</li>
 *   <li>{@code CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY}/{@code FLUID_HANDLER_CAPABILITY} - this mod's
 *       single fluid-handler capability token is {@link CapUtil#CAP_FLUIDS}.</li>
 *   <li>{@code FluidStack.amount} (field) -&gt; {@code getAmount()}/{@code setAmount(int)}; {@code new
 *       FluidStack(FluidStack, int)} -&gt; {@code copyWithAmount(int)}; {@code writeToNBT}/{@code
 *       loadFluidStackFromNBT} (removed - modern FluidStack serialises via {@code Codec}, which needs registry
 *       access this static context doesn't have) -&gt; replaced with a small hand-rolled fluid-id + amount NBT
 *       encoding, the same approach already used by {@code FluidStackRef} elsewhere in this mod;
 *       {@code isFluidEqual(FluidStack)} -&gt; direct {@code Fluid} reference-equality (fluids are registry
 *       singletons).</li>
 *   <li>{@code ItemStack.getSubCompound(String)} - removed (no NBT sub-compound concept); the fluid tag is now
 *       nested inside this stack's single {@code CustomData} compound via {@link NBTUtilBC#getItemData}.</li>
 *   <li>{@code getUnlocalizedName()} -&gt; {@code Item#getDescriptionId()}; {@code FluidStack#getLocalizedName()}
 *       -&gt; {@code FluidStack#getHoverName()} (returns a {@code Component}).</li>
 *   <li><b>TODO:</b> the heatable-fluid special-cased display name (originally checking
 *       {@code fluid.getFluid() instanceof BCFluid}) is dropped for now - {@code BCFluid} itself currently extends
 *       the removed {@code net.minecraftforge.fluids.Fluid} and needs its own port to the modern {@code Fluid}/
 *       {@code FluidType} split before that branch can be restored (tracked separately).</li>
 *   <li>{@code Item#addSubItems(CreativeModeTab, NonNullList)} (1.12.2, the per-item "list my sub-variants in
 *       this creative tab" hook, overridden here as a no-op to suppress listing every single fluid variant) has
 *       no modern equivalent at all - {@code Item} no longer has any per-item creative-tab hook; a {@code
 *       CreativeModeTab}'s contents are entirely up to its own {@code DisplayItemsGenerator}, registered when
 *       the tab itself is built. The fix is simply to never register this item with any tab's {@code
 *       displayItems(...)} generator in the first place, so the override (and the import it needed) is gone.</li>
 *   <li>{@code net.minecraft.world.item} is {@code @NullMarked} (JSpecify) upstream, but this codebase doesn't
 *       use JSpecify annotations elsewhere - adopting it project-wide is out of scope for this port, so the
 *       resulting "override doesn't repeat the @NullMarked contract" nags are suppressed here rather than
 *       mixing annotation systems for just this one class (same choice already made for {@code Tank}/{@code
 *       ItemHandlerSimple}).</li>
 * </ul> */
@SuppressWarnings("NullableProblems")
public class ItemFragileFluidContainer extends ItemBC_Neptune implements IItemFluidShard {

    // Half of a bucket
    public static final int MAX_FLUID_HELD = 500;

    public ItemFragileFluidContainer(String id) {
        super(id, new Item.Properties().stacksTo(1));
    }

    public ICapabilityProvider createFluidHandler(ItemStack stack) {
        return new FragileFluidHandler(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack fluid = getFluid(stack);

        Component localized;
        if (fluid == null) {
            localized = Component.literal("ERROR! NULL FLUID!");
        } else {
            localized = fluid.getHoverName();
        }
        return Component.translatable(getDescriptionId() + ".name", localized);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
        ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag
    ) {
        CompoundTag nbt = NBTUtilBC.getItemData(stack);
        CompoundTag fluidTag = nbt.getCompoundOrEmpty("fluid");
        FluidStack fluid = readFluid(fluidTag);
        if (fluid != null && fluid.getAmount() > 0) {
            builder.accept(Component.literal(LocaleUtil.localizeFluidStaticAmount(fluid.getAmount(), MAX_FLUID_HELD)));
        }
    }

    @Override
    public void addFluidDrops(NonNullList<ItemStack> toDrop, FluidStack fluid) {
        if (fluid == null) {
            return;
        }
        int amount = fluid.getAmount();
        if (amount >= MAX_FLUID_HELD) {
            FluidStack fluid2 = fluid.copyWithAmount(MAX_FLUID_HELD);
            while (amount >= MAX_FLUID_HELD) {
                ItemStack stack = new ItemStack(this);
                setFluid(stack, fluid2);
                amount -= MAX_FLUID_HELD;
                toDrop.add(stack);
            }
        }
        if (amount > 0) {
            ItemStack stack = new ItemStack(this);
            setFluid(stack, fluid.copyWithAmount(amount));
            toDrop.add(stack);
        }
    }

    static void setFluid(ItemStack container, FluidStack fluid) {
        CompoundTag nbt = NBTUtilBC.getItemData(container);
        nbt.put("fluid", writeFluid(fluid));
        NBTUtilBC.setItemData(container, nbt);
    }

    @Nullable
    static FluidStack getFluid(ItemStack container) {
        if (container.isEmpty()) {
            return null;
        }
        CompoundTag nbt = NBTUtilBC.getItemData(container);
        if (!nbt.contains("fluid")) {
            return null;
        }
        return readFluid(nbt.getCompoundOrEmpty("fluid"));
    }

    private static CompoundTag writeFluid(FluidStack fluid) {
        CompoundTag tag = new CompoundTag();
        Identifier id = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        tag.putString("id", id.toString());
        tag.putInt("amount", fluid.getAmount());
        return tag;
    }

    @Nullable
    private static FluidStack readFluid(CompoundTag tag) {
        if (!tag.contains("id")) {
            return null;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(Identifier.parse(tag.getStringOr("id", ""))).map(Holder::value).orElse(null);
        if (fluid == null) {
            return null;
        }
        int amount = tag.getIntOr("amount", 0);
        return new FluidStack(fluid, amount);
    }

    /** <b>Porting note:</b> previously implemented the deprecated-for-removal {@code IFluidHandlerItem}
     * (itself extending {@code IFluidHandler}, plus {@code getContainer()}). Migrated to {@link IFluidHandlerAdv}
     * (a {@code ResourceHandler<FluidResource>}); since this container never accepts fluid via this capability
     * (the original {@code fill} always returned 0 too - it's filled some other way, presumably crafting), the
     * added {@code drain(IFluidFilter, int, boolean)} just delegates to the same single-tank logic as the plain
     * {@link #extract}. Doesn't reference any {@link ItemFragileFluidContainer} instance state (only its
     * {@code static} helpers), so it's {@code static} itself rather than an inner class. */
    public static class FragileFluidHandler implements IFluidHandlerAdv, ICapabilityProvider {

        @Nonnull
        private ItemStack container;

        public FragileFluidHandler(@Nonnull ItemStack container) {
            this.container = container;
        }

        @Override
        public boolean hasCapability(Capability<?> capability, Direction facing) {
            return getCapability(capability, facing) != null;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCapability(Capability<T> capability, Direction facing) {
            if (capability == CapUtil.CAP_FLUIDS) {
                return (T) this;
            }
            return null;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            FluidStack fluid = ItemFragileFluidContainer.getFluid(container);
            return fluid == null ? FluidResource.EMPTY : FluidResource.of(fluid);
        }

        @Override
        public long getAmountAsLong(int index) {
            FluidStack fluid = ItemFragileFluidContainer.getFluid(container);
            return fluid == null ? 0 : fluid.getAmount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return MAX_FLUID_HELD;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return true;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            FluidStack fluid = ItemFragileFluidContainer.getFluid(container);
            if (fluid == null || amount <= 0 || !resource.matches(fluid)) {
                return 0;
            }
            int toDrain = Math.min(amount, fluid.getAmount());
            int remaining = fluid.getAmount() - toDrain;
            if (remaining <= 0) {
                container = StackUtil.EMPTY;
            } else {
                setFluid(container, fluid.copyWithAmount(remaining));
            }
            return toDrain;
        }

        @Override
        public FluidStack drain(IFluidFilter filter, int maxDrain, boolean doDrain) {
            FluidStack fluid = ItemFragileFluidContainer.getFluid(container);
            if (fluid == null || filter == null || !filter.matches(fluid)) {
                return FluidStack.EMPTY;
            }
            try (Transaction tx = Transaction.openRoot()) {
                int extracted = extract(0, FluidResource.of(fluid), maxDrain, tx);
                if (doDrain) {
                    tx.commit();
                }
                return fluid.copyWithAmount(extracted);
            }
        }

        @Nonnull
        public ItemStack getContainer() {
            return container;
        }
    }
}
