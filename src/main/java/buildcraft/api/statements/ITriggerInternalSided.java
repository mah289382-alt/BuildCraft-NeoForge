package buildcraft.api.statements;

import net.minecraft.core.Direction;

/**
 * <b>Porting note:</b> {@code Direction} → {@code Direction}.
 */
public interface ITriggerInternalSided extends ITrigger {
    boolean isTriggerActive(Direction side, IStatementContainer source, IStatementParameter[] parameters);
}
