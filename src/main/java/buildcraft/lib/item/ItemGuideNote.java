package buildcraft.lib.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public class ItemGuideNote extends ItemBC_Neptune {

    public ItemGuideNote(String id) {
        super(id);
    }

    /** Not called yet - intended for the not-yet-implemented notes system (see {@code XmlPageLoader}'s {@code
     * <note>}-tag TODO and {@link #use}'s TODO below); kept as real API rather than deleted. */
    public static String getNoteId(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.copyTag().getStringOr("note_id", "");
    }

    /** Not called yet - see {@link #getNoteId}'s note. */
    public ItemStack storeNoteId(String noteId) {
        ItemStack stack = new ItemStack(this);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("note_id", noteId));
        return stack;
    }

    // Porting note: net.minecraft.world.item is @NullMarked; this codebase doesn't annotate with JSpecify, so
    // the override below isn't itself annotated and trips the IDE's "not annotated overrides @NullMarked"
    // warning - suppressed rather than adopting JSpecify project-wide.
    @SuppressWarnings("NullableProblems")
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // TODO: open GuideNote screen via player.openMenu(menuProvider).
        // Old: player.openGui(BCLib.INSTANCE, 1, world, 0, 0, 0)
        // Requires GuideNote MenuType + AbstractContainerMenu + Screen — not yet ported.
        return InteractionResult.SUCCESS;
    }
}
