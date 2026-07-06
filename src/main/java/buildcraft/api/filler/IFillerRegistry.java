package buildcraft.api.filler;

import java.util.Collection;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

import buildcraft.api.statements.IStatement;

/** <b>Porting note:</b> {@code BlockPos} → {@code net.minecraft.core.BlockPos}. */
public interface IFillerRegistry {
    void addPattern(IFillerPattern pattern);

    /** @return An {@link IFillerPattern} from its {@link IStatement#getUniqueTag()} */
    @Nullable
    IFillerPattern getPattern(String name);

    Collection<IFillerPattern> getPatterns();

    IFilledTemplate createFilledTemplate(BlockPos pos, BlockPos size);
}
