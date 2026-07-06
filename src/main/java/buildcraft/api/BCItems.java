package buildcraft.api;

import net.minecraft.world.item.Item;

import buildcraft.api.items.FluidItemDrops;

/**
 * Public API references to BuildCraft items. Fields are populated by each module's DeferredRegister at registration
 * time (see {@code BCLibItems}, {@code BCCoreItems}, etc.).
 *
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.item.Item} → {@code net.minecraft.world.item.Item}</li>
 *   <li>{@code @ObjectHolder} removed — NeoForge dropped this annotation. Fields are populated explicitly
 *       by each module's registration class via the DeferredRegister/DeferredItem pattern.</li>
 * </ul>
 */
public class BCItems {

    public static class Lib {
        public static Item GUIDE = null;
        public static Item GUIDE_NOTE = null;
        public static Item DEBUGGER = null;
    }

    public static class Core {
        public static Item GEAR_WOOD = null;
        public static Item GEAR_STONE = null;
        public static Item GEAR_IRON = null;
        public static Item GEAR_GOLD = null;
        public static Item GEAR_DIAMOND = null;
        public static Item WRENCH = null;
        public static Item PAINTBRUSH = null;
        public static Item LIST = null;
        public static Item MAP_LOCATION = null;
        public static Item MARKER_CONNECTOR = null;
        public static Item VOLUME_BOX = null;
        public static Item GOGGLES = null;

        /** It is recommended that you refer to {@link FluidItemDrops#item} when creating fluid drops rather than
         * this. */
        public static Item FRAGILE_FLUID_SHARD = null;
    }

    public static class Builders {

    }

    public static class Energy {
        public static Item GLOB_OF_OIL = null;
    }

    public static class Factory {
        public static Item PLASTIC_SHEET = null;
        public static Item WATER_GEL = null;
        public static Item GELLED_WATER = null;
    }

    public static class Transport {
        public static Item PLUG_BLOCKER = null;
        public static Item PLUG_POWER_ADAPTOR = null;

        public static Item PIPE_STRUCTURE = null;
        public static Item PIPE_WOOD_ITEM = null;
        public static Item PIPE_EMZULI_ITEM = null;
        public static Item PIPE_DIAMOND_WOOD_ITEM = null;
        public static Item PIPE_WOOD_FLUID = null;
        public static Item PIPE_DIAMOND_WOOD_FLUID = null;
    }

    public static class Silicon {
        public static Item REDSTONE_CHIPSET = null;

        public static Item PLUG_PULSAR = null;
    }

    public static class Robotics {

    }
}
