package buildcraft.api.core;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.util.math.BlockPos} → {@code net.minecraft.core.BlockPos}</li>
 *   <li>{@code Level} → {@code Level}</li>
 * </ul>
 */
public class AreaProviders {
    public static final List<IAreaProviderGetter> providers = new ArrayList<>();

    public interface IAreaProviderGetter {
        /** @return All of the {@link IAreaProvider}'s that contain the specified block psoition. */
        List<IAreaProvider> getAreaProviders(Level world, BlockPos at);
    }

    public static List<IAreaProvider> getAreaProviders(Level world, BlockPos at) {
        List<IAreaProvider> list = new ArrayList<>();
        for (IAreaProviderGetter getter : providers) {
            list.addAll(getter.getAreaProviders(world, at));
        }
        return list;
    }
}
