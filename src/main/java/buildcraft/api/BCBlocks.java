package buildcraft.api;

import net.minecraft.world.level.block.Block;

/**
 * Public API references to BuildCraft blocks. Fields are populated by each module's DeferredRegister at registration
 * time (see {@code BCCoreBlocks}, {@code BCBuildersBlocks}, etc.).
 *
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.block.Block} → {@code net.minecraft.world.level.block.Block}</li>
 *   <li>{@code @ObjectHolder} removed — NeoForge dropped this annotation. Fields are populated explicitly
 *       by each module's registration class via the DeferredRegister/DeferredBlock pattern.</li>
 * </ul>
 */
public class BCBlocks {

    public static class Core {
        public static Block SPRING = null;
        public static Block DECORATED = null;
        public static Block ENGINE = null;
        public static Block MARKER_VOLUME = null;
        public static Block MARKER_PATH = null;
    }

    public static class Builders {
        public static Block ARCHITECT = null;
        public static Block BUILDER = null;
        public static Block FILLER = null;
        public static Block LIBRARY = null;
        public static Block REPLACER = null;
        public static Block QUARRY = null;
        public static Block FRAME = null;
    }

    public static class Energy {
        // Fluid blocks can be accessed ~somewhere else~
    }

    public static class Factory {
        public static Block AUTOWORKBENCH_ITEM = null;
        public static Block MINING_WELL = null;
        public static Block PUMP = null;
        public static Block TUBE = null;
        public static Block FLOOD_GATE = null;
        public static Block TANK = null;
        public static Block CHUTE = null;
        public static Block WATER_GEL = null;
        public static Block DISTILLER = null;
        public static Block HEAT_EXCHANGE = null;
    }

    public static class Transport {
        public static Block FILTERED_BUFFER = null;
        public static Block PIPE_HOLDER = null;
    }

    public static class Silicon {
        public static Block LASER = null;
        public static Block ASSEMBLY_TABLE = null;
        public static Block ADVANCED_CRAFTING_TABLE = null;
        public static Block INTEGRATION_TABLE = null;
        public static Block CHARGING_TABLE = null;
        public static Block PROGRAMMING_TABLE = null;
    }

    public static class Robotics {

    }
}
