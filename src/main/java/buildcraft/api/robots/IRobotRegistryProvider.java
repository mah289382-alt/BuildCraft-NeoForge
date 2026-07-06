package buildcraft.api.robots;

import net.minecraft.world.level.Level;

/** <b>Porting note:</b> {@code Level} → {@code Level}. */
public interface IRobotRegistryProvider {
    IRobotRegistry getRegistry(Level world);
}
