/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.tile;

import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.Identifier;

import buildcraft.lib.net.MessageContext;
import buildcraft.lib.net.Side;

import buildcraft.api.core.EnumPipePart;
import buildcraft.api.recipes.AssemblyRecipe;

import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.net.IMessage;
import buildcraft.lib.misc.InventoryUtil;
import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.data.IdAllocator;
import buildcraft.lib.net.MessageManager;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.recipe.AssemblyRecipeRegistry;
import buildcraft.lib.tile.TileBC_Neptune;
import buildcraft.lib.tile.item.ItemHandlerManager;
import buildcraft.lib.tile.item.ItemHandlerSimple;

import buildcraft.silicon.BCSiliconBlocks;
import buildcraft.silicon.EnumAssemblyRecipeState;

// Porting note: AssemblyRecipe is its own API's documented "TEMPORARY CLASS DO NOT USE!" placeholder (see its
// own @Deprecated javadoc) - this tile is exactly the kind of consumer that has to keep using it until that
// API gets a real replacement, so the deprecation warnings below are suppressed rather than worked around,
// matching the same conclusion already reached for GuideAssemblyRecipes/GuidePageStandInRecipes.
@SuppressWarnings("deprecation")
public class TileAssemblyTable extends TileLaserTableBase {
    public static final IdAllocator IDS = TileBC_Neptune.IDS.makeChild("assembly_table");
    public static final int NET_RECIPE_STATE = IDS.allocId("RECIPE_STATE");

    public final ItemHandlerSimple inv = itemManager.addInvHandler(
        "inv",
        3 * 4,
        ItemHandlerManager.EnumAccess.BOTH,
        EnumPipePart.VALUES
    );
    public SortedMap<AssemblyInstruction, EnumAssemblyRecipeState> recipesStates = new TreeMap<>();
    // Did the TODO: only rescan AssemblyRecipeRegistry (potentially many recipes) for newly-possible recipes
    // when inv actually changed, instead of unconditionally every tick. Set on load (so the first update() still
    // does one pass) and whenever onSlotChange fires for inv specifically.
    private boolean recipesDirty = true;

    private static final Identifier ADVANCEMENT = Identifier.parse("buildcraftsilicon:precision_crafting");

    public TileAssemblyTable(BlockPos pos, BlockState state) {
        super(BCSiliconBlocks.TILE_ASSEMBLY_TABLE.get(), pos, state);
    }

    @Override
    public IdAllocator getIdAllocator() {
        return IDS;
    }

    @Override
    protected void onSlotChange(ItemHandlerSimple handler, int slot, @Nonnull ItemStack before, @Nonnull ItemStack after) {
        super.onSlotChange(handler, slot, before, after);
        if (handler == inv) {
            recipesDirty = true;
        }
    }

    private void updateRecipes() {
        boolean changed = false;
        if (recipesDirty) {
            recipesDirty = false;
            for (AssemblyRecipe recipe: AssemblyRecipeRegistry.REGISTRY.values()) {
                // Porting note: StacksResourceHandler#stacks is protected (a different package to this class) -
                // snapshot the slots into a NonNullList via the public getSlots()/getStackInSlot(int) pair instead,
                // matching the same fix already applied to the sibling TileLaserTableBase#extract.
                NonNullList<ItemStack> invStacks = NonNullList.withSize(inv.getSlots(), ItemStack.EMPTY);
                for (int i = 0; i < inv.getSlots(); i++) {
                    invStacks.set(i, inv.getStackInSlot(i));
                }
                Set<ItemStack> outputs = recipe.getOutputs(invStacks);
                for (ItemStack out: outputs) {
                    boolean found = false;
                    for (AssemblyInstruction instruction: recipesStates.keySet()) {
                        if (instruction.recipe == recipe && out == instruction.output) {
                            found = true;
                            break;
                        }
                    }
                    AssemblyInstruction instruction = new AssemblyInstruction(recipe, out);
                    if (!found && !recipesStates.containsKey(instruction)) {
                        recipesStates.put(instruction, EnumAssemblyRecipeState.POSSIBLE);
                        changed = true;
                    }
                }
            }
        }

        boolean findActive = false;
        for (Iterator<Map.Entry<AssemblyInstruction, EnumAssemblyRecipeState>> iterator = recipesStates.entrySet().iterator(); iterator.hasNext();) {
            Map.Entry<AssemblyInstruction, EnumAssemblyRecipeState> entry = iterator.next();
            AssemblyInstruction instruction = entry.getKey();
            EnumAssemblyRecipeState state = entry.getValue();
            boolean enough = extract(inv, instruction.recipe.getInputsFor(instruction.output), true, false);
            if (state == EnumAssemblyRecipeState.POSSIBLE) {
                if (!enough) {
                    iterator.remove();
                    changed = true;
                }
            } else {
                if (enough) {
                    if (state == EnumAssemblyRecipeState.SAVED) {
                        state = EnumAssemblyRecipeState.SAVED_ENOUGH;
                        changed = true;
                    }
                } else {
                    if (state != EnumAssemblyRecipeState.SAVED) {
                        state = EnumAssemblyRecipeState.SAVED;
                        changed = true;
                    }
                }
            }
            if (state == EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE) {
                findActive = true;
            }
            entry.setValue(state);
        }
        if (!findActive) {
            for (Map.Entry<AssemblyInstruction, EnumAssemblyRecipeState> entry : recipesStates.entrySet()) {
                EnumAssemblyRecipeState state = entry.getValue();
                if (state == EnumAssemblyRecipeState.SAVED_ENOUGH) {
                    state = EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE;
                    entry.setValue(state);
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            sendNetworkGuiUpdate(NET_GUI_DATA);
        }
    }

    private AssemblyInstruction getActiveRecipe() {
        return recipesStates.entrySet().stream().filter(entry -> entry.getValue() == EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private void activateNextRecipe() {
        AssemblyInstruction activeRecipe = getActiveRecipe();
        if (activeRecipe != null) {
            int index = 0;
            int activeIndex = 0;
            boolean isActiveLast = false;
            long enoughCount = recipesStates.values().stream().filter(state -> state == EnumAssemblyRecipeState.SAVED_ENOUGH || state == EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE).count();
            if (enoughCount <= 1) {
                return;
            }
            for (Map.Entry<AssemblyInstruction, EnumAssemblyRecipeState> entry : recipesStates.entrySet()) {
                EnumAssemblyRecipeState state = entry.getValue();
                if (state == EnumAssemblyRecipeState.SAVED_ENOUGH) {
                    isActiveLast = false;
                }
                if (state == EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE) {
                    state = EnumAssemblyRecipeState.SAVED_ENOUGH;
                    entry.setValue(state);
                    activeIndex = index;
                    isActiveLast = true;
                }
                index++;
            }
            index = 0;
            for (Map.Entry<AssemblyInstruction, EnumAssemblyRecipeState> entry : recipesStates.entrySet()) {
                AssemblyRecipe recipe = entry.getKey().recipe;
                EnumAssemblyRecipeState state = entry.getValue();
                if (state == EnumAssemblyRecipeState.SAVED_ENOUGH && recipe != activeRecipe.recipe && (index > activeIndex || isActiveLast)) {
                    state = EnumAssemblyRecipeState.SAVED_ENOUGH_ACTIVE;
                    entry.setValue(state);
                    break;
                }
                index++;
            }
        }
    }

    @Override
    public long getTarget() {
        return Optional.ofNullable(getActiveRecipe()).map(instruction -> instruction.recipe.getRequiredMicroJoulesFor(instruction.output)).orElse(0L);
    }

    @Override
    public void update() {
        super.update();

        if (world.isClientSide()) {
            return;
        }

        updateRecipes();

        if (getTarget() > 0) {
            AdvancementUtil.unlockAdvancement(getOwner().id(), ADVANCEMENT);
            if (power >= getTarget()) {
                AssemblyInstruction instruction = getActiveRecipe();
                extract(inv, instruction.recipe.getInputsFor(instruction.output), false, false);

                // Porting note: TileAssemblyTable#getWorld()/#getPos() don't exist - world (the field)/
                // getBlockPos() are the real modern equivalents.
                InventoryUtil.addToBestAcceptor(world, getBlockPos(), null, instruction.output.copy());

                power -= getTarget();
                activateNextRecipe();
            }
            sendNetworkGuiUpdate(NET_GUI_DATA);
        }
    }

    @Override
    public CompoundTag writeToNBT(CompoundTag nbt) {
        super.writeToNBT(nbt);
        ListTag recipesStatesTag = new ListTag();
        recipesStates.forEach((instruction, state) -> {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putString("recipe", String.valueOf(instruction.recipe.getRegistryName()));
            // Porting note: ItemStack#serializeNBT() is gone - see NBTUtilBC#writeItemStack's own porting note.
            entryTag.put("output", NBTUtilBC.writeItemStack(instruction.output));
            entryTag.putInt("state", state.ordinal());
            // Porting note: ListTag#appendTag(Tag) was renamed to add(Tag) (inherited from AbstractList<Tag>).
            recipesStatesTag.add(entryTag);
        });
        nbt.put("recipes_states", recipesStatesTag);
        return nbt;
    }

    @Override
    public void readFromNBT(CompoundTag nbt) {
        super.readFromNBT(nbt);
        recipesStates.clear();
        ListTag recipesStatesTag = nbt.getListOrEmpty("recipes_states");
        // Porting note: ListTag#tagCount()/#getCompoundTagAt(int) were renamed to size()/getCompoundOrEmpty(int).
        for (int i = 0; i < recipesStatesTag.size(); i++) {
            CompoundTag entryTag = recipesStatesTag.getCompoundOrEmpty(i);
            String name = entryTag.getStringOr("recipe", "");
            if (entryTag.contains("output")) {
                // Porting note: new ItemStack(CompoundTag) is gone - see NBTUtilBC#readItemStack's own note.
                AssemblyInstruction instruction = lookupRecipe(name, NBTUtilBC.readItemStack(entryTag.getCompoundOrEmpty("output")));
                if (instruction != null)
                    recipesStates.put(instruction, EnumAssemblyRecipeState.values()[entryTag.getIntOr("state", 0)]);
            }
        }
    }

    @Override
    public void writePayload(int id, PacketBufferBC buffer, Side side) {
        super.writePayload(id, buffer, side);

        if (id == NET_GUI_DATA) {
            buffer.writeInt(recipesStates.size());
            recipesStates.forEach((instruction, state) -> {
                buffer.writeString(String.valueOf(instruction.recipe.getRegistryName()));
                buffer.writeItemStack(instruction.output);
                buffer.writeInt(state.ordinal());
            });
        }
    }

    @Override
    public void readPayload(int id, PacketBufferBC buffer, Side side, MessageContext ctx) throws IOException {
        super.readPayload(id, buffer, side, ctx);

        if (id == NET_GUI_DATA) {
            recipesStates.clear();
            int count = buffer.readInt();
            for (int i = 0; i < count; i++) {
                AssemblyInstruction instruction = lookupRecipe(buffer.readString(), buffer.readItemStack());
                recipesStates.put(instruction, EnumAssemblyRecipeState.values()[buffer.readInt()]);
            }
        }

        if (id == NET_RECIPE_STATE) {
            AssemblyInstruction recipe = lookupRecipe(buffer.readString(), buffer.readItemStack());
            EnumAssemblyRecipeState state = EnumAssemblyRecipeState.values()[buffer.readInt()];
            if (recipesStates.containsKey(recipe)) {
                recipesStates.put(recipe, state);
                sendNetworkUpdate(NET_GUI_DATA);
            }
        }
    }

    public void sendRecipeStateToServer(AssemblyInstruction instruction, EnumAssemblyRecipeState state) {
        IMessage message = createMessage(NET_RECIPE_STATE, (buffer) -> {
            buffer.writeString(String.valueOf(instruction.recipe.getRegistryName()));
            buffer.writeItemStack(instruction.output);
            buffer.writeInt(state.ordinal());
        });
        MessageManager.sendToServer(message);
    }

    @Override
    public void getDebugInfo(List<String> left, List<String> right, Direction side) {
        super.getDebugInfo(left, right, side);
        left.add("recipes - " + recipesStates.size());
        left.add("target - " + LocaleUtil.localizeMj(getTarget()));
    }

    @Nullable
    private AssemblyInstruction lookupRecipe(String name, ItemStack output) {
        AssemblyRecipe recipe = AssemblyRecipeRegistry.REGISTRY.get(Identifier.parse(name));
        return recipe != null ? new AssemblyInstruction(recipe, output) : null;
    }

    public static class AssemblyInstruction implements Comparable<AssemblyInstruction> {
        public final AssemblyRecipe recipe;
        public final ItemStack output;

        private AssemblyInstruction(AssemblyRecipe recipe, ItemStack output) {
            this.recipe = recipe;
            this.output = output;
        }

        @Override
        public int compareTo(AssemblyInstruction o) {
            // Porting note: ItemStack#serializeNBT() is gone - see NBTUtilBC#writeItemStack's own porting note.
            return recipe.compareTo(o.recipe)
                + NBTUtilBC.writeItemStack(output).toString().compareTo(NBTUtilBC.writeItemStack(o.output).toString());
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof AssemblyInstruction instruction)) return false;
            // Porting note: AssemblyRecipe#getRegistryName() is @Nullable - Objects.equals(...) handles a null
            // registry name on either side safely, where a direct .equals() call would risk an NPE.
            return Objects.equals(recipe.getRegistryName(), instruction.recipe.getRegistryName())
                && ItemStack.matches(output, instruction.output);
        }
    }
}
