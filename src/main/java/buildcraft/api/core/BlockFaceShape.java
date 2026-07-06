package buildcraft.api.core;

/**
 * <b>Porting note:</b> {@code net.minecraft.block.state.BlockFaceShape} was removed entirely in modern Minecraft.
 * This is a local re-creation of the 1.12.2 enum (used purely for BuildCraft's own internal logic - it is no
 * longer queried by vanilla/Forge code) so that the original BuildCraft logic can be preserved unchanged.
 */
public enum BlockFaceShape {
    SOLID,
    BOWL,
    CENTER_SMALL,
    MIDDLE_POLE_THIN,
    CENTER,
    MIDDLE_POLE,
    CENTER_BIG,
    MIDDLE_POLE_THICK,
    UNDEFINED;
}
