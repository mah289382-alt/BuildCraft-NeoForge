package buildcraft.lib.client.guide.entry;

import net.minecraft.world.item.ItemStack;

import buildcraft.lib.misc.ItemStackKey;

public record ItemStackValueFilter(ItemStackKey stack, boolean matchMeta, boolean matchNbt) {

    public ItemStackValueFilter(ItemStack stack) {
        // Porting note: ItemStack#getHasSubtypes() doesn't exist any more - 1.12 metadata-variant items (e.g.
        // wool colours) are all separate registered Items now, so there's no "has subtypes" concept left to
        // query. matchMeta is effectively a no-op downstream already (see PageEntryItemStack's own porting
        // note on this), so this just uses the same default it falls back to there.
        this(new ItemStackKey(stack), true, false);
    }

    @Override
    public String toString() {
        String matchString;
        if (matchMeta) {
            matchString = matchNbt ? "Matching meta+NBT of " : "Matching meta of ";
        } else if (matchNbt) {
            matchString = "Matching NBT of ";
        } else {
            matchString = "";
        }
        return matchString + stack.baseStack;
    }
}
