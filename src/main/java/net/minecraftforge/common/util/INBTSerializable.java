package net.minecraftforge.common.util;

import net.minecraft.nbt.Tag;

/**
 * <b>Porting note:</b> Local compatibility shim - {@code INBTSerializable} was removed in this MC version (NBT
 * read/write moved to ValueInput/ValueOutput), but BuildCraft uses it as a generic bound across several classes
 * (e.g. {@code TankManager}, {@code ItemHandlerManager}, {@code ItemHandlerSimple}). Re-implementing it here under
 * its original Forge package keeps all existing imports/usages working unchanged.
 */
public interface INBTSerializable<T extends Tag> {
    T serializeNBT();

    void deserializeNBT(T nbt);
}
