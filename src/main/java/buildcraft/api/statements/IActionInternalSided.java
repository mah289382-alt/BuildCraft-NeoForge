package buildcraft.api.statements;

import net.minecraft.core.Direction;

/**
 * <b>Porting note:</b> {@code Direction} → {@code Direction}.
 */
public interface IActionInternalSided extends IAction {
    void actionActivate(Direction side, IStatementContainer source, IStatementParameter[] parameters);
}
