/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.core;

import java.util.HashMap;
import java.util.Set;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import net.neoforged.fml.ModList;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code net.minecraft.block.Block} → {@code net.minecraft.world.level.block.Block}</li>
 *   <li>{@code Identifier} → {@code Identifier}</li>
 *   <li>{@code Level} → {@code Level}</li>
 *   <li>{@code net.minecraft.util.math.BlockPos} → {@code net.minecraft.core.BlockPos}</li>
 *   <li>{@code Loader.instance().getIndexedModList()} → {@code ModList.get().getModContainerById(id)}</li>
 *   <li>{@code Loader.instance().activeModContainer()} — there is no direct NeoForge equivalent reachable from
 *       a static API context; callers should pass an explicit mod id. {@link #nameToResourceLocation(String, String)}
 *       was added taking an explicit fallback namespace; the original single-arg overload now throws if no domain
 *       is present.</li>
 * </ul>
 */
public final class BuildCraftAPI {
    public static IFakePlayerProvider fakePlayerProvider;

    public static final Set<Block> softBlocks = Sets.newHashSet();
    public static final HashMap<String, IWorldProperty> worldProperties = Maps.newHashMap();

    /** Deactivate constructor */
    private BuildCraftAPI() {}

    public static String getVersion() {
        return ModList.get().getModContainerById("buildcraftlib")
            .map(container -> container.getModInfo().getVersion().toString())
            .orElse("UNKNOWN VERSION");
    }

    public static IWorldProperty getWorldProperty(String name) {
        return worldProperties.get(name);
    }

    public static void registerWorldProperty(String name, IWorldProperty property) {
        if (worldProperties.containsKey(name)) {
            BCLog.logger.warn("The WorldProperty key '" + name + "' is being overridden with " + property.getClass().getSimpleName() + "!");
        }
        worldProperties.put(name, property);
    }

    public static boolean isSoftBlock(Level world, BlockPos pos) {
        return worldProperties.get("soft").get(world, pos);
    }

    /** @deprecated Use {@link #nameToResourceLocation(String, String)}, providing an explicit fallback namespace -
     *              {@code Loader.instance().activeModContainer()} has no direct NeoForge equivalent. */
    @Deprecated
    public static Identifier nameToResourceLocation(String name) {
        if (name.indexOf(':') > 0) return Identifier.parse(name);
        throw new IllegalStateException("Illegal recipe name " + name + ". Provide domain id to register it correctly.");
    }

    /** @param fallbackNamespace The namespace to use if {@code name} doesn't already contain one. */
    public static Identifier nameToResourceLocation(String name, String fallbackNamespace) {
        if (name.indexOf(':') > 0) return Identifier.parse(name);
        return Identifier.fromNamespaceAndPath(fallbackNamespace, name);
    }
}
