/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.core.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nonnull;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import buildcraft.api.core.IBox;
import buildcraft.api.items.IMapLocation.MapLocationType;

import buildcraft.lib.client.render.DetachedRenderer;
import buildcraft.lib.client.render.laser.LaserBoxRenderer;
import buildcraft.lib.client.render.laser.LaserData_BC8;
import buildcraft.lib.client.render.laser.LaserData_BC8.LaserType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.marker.MarkerCache;
import buildcraft.lib.marker.MarkerSubCache;
import buildcraft.lib.misc.MatrixUtil;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.misc.VecUtil;
import buildcraft.lib.misc.data.Box;

import buildcraft.core.BCCoreItems;
import buildcraft.core.item.ItemMapLocation;
import buildcraft.core.item.ItemMarkerConnector;

/** <b>Porting note:</b>
 * <ul>
 *   <li>{@code javax.vecmath} -&gt; JOML (see {@link MatrixUtil}, already ported).</li>
 *   <li>{@code WorldClient} -&gt; {@code ClientLevel}; {@code Minecraft.world} -&gt; {@code Minecraft.level}.</li>
 *   <li>{@code RenderWorldLastEvent} (removed) -&gt; {@link RenderLevelStageEvent.AfterLevel} (the last of the
 *       ordered {@code RenderLevelStageEvent} sub-stages, the closest modern equivalent of "after everything else
 *       in the world has been rendered"). Partial ticks come from {@code Minecraft.getDeltaTracker()} now rather
 *       than a field on the event.</li>
 *   <li>{@code GL11.glTranslated(...)} (raw immediate-mode GL, no longer meaningful - there is no GL matrix stack)
 *       -&gt; the translation is now applied directly to each {@code Vec3} before constructing the laser, matching
 *       the camera-relative-coordinates convention established elsewhere in this port (see
 *       {@code DetachedRenderer}'s porting note).</li>
 *   <li>{@code BlockPos.toLong()} -&gt; {@code asLong()}.</li>
 *   <li><b>TODO:</b> the F3 debug-screen "server vs client debug info" overlay ({@code renderOverlay}/
 *       {@code appendDiff}, originally hooked via {@code RenderGameOverlayEvent.Text}) is dropped for now -
 *       1.21's F3 screen is a structured {@code DebugScreenEntry} registry (registered via NeoForge's
 *       {@code RegisterDebugEntriesEvent}), not a simple "append strings to a left/right list" event any more;
 *       restoring this needs a real {@code DebugScreenEntry} implementation, tracked separately.</li>
 * </ul> */
public class RenderTickListener {
    private static final Vec3[][][] MAP_LOCATION_POINT = new Vec3[6][][];

    private static final Box LAST_RENDERED_MAP_LOC = new Box();

    static {
        double[][][] upFace = { // Comments for formatting
            { { 0.5, 0.9, 0.5 }, { 0.5, 1.6, 0.5 } }, // Main line
            { { 0.5, 0.9, 0.5 }, { 0.8, 1.2, 0.5 } }, // First arrow part (+X)
            { { 0.5, 0.9, 0.5 }, { 0.2, 1.2, 0.5 } }, // Second arrow part (-X)
            { { 0.5, 0.9, 0.5 }, { 0.5, 1.2, 0.8 } }, // Third arrow part (+Z)
            { { 0.5, 0.9, 0.5 }, { 0.5, 1.2, 0.2 } }, // Forth arrow part (-Z)
        };

        for (Direction face : Direction.values()) {
            Matrix4f matrix = MatrixUtil.rotateTowardsFace(Direction.UP, face);
            Vec3[][] arr = new Vec3[5][2];
            for (int i = 0; i < 5; i++) {
                for (int j = 0; j < 2; j++) {
                    double[] from = upFace[i][j];
                    Vector3f point = new Vector3f((float) from[0], (float) from[1], (float) from[2]);
                    matrix.transformPosition(point);
                    Vec3 to = new Vec3(point.x, point.y, point.z);
                    arr[i][j] = to;
                }
            }

            MAP_LOCATION_POINT[face.ordinal()] = arr;
        }
    }

    @SubscribeEvent
    public static void renderLast(RenderLevelStageEvent.AfterLevel event) {
        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        renderHeldItemInWorld(partialTicks);
    }

    private static void renderHeldItemInWorld(float partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack mainHand = StackUtil.asNonNull(player.getMainHandItem());
        ItemStack offHand = StackUtil.asNonNull(player.getOffhandItem());
        ClientLevel world = mc.level;

        Profiler.get().push("bc");
        Profiler.get().push("renderWorld");

        DetachedRenderer.fromWorldOriginPre(player, partialTicks);

        Item mainHandItem = mainHand.getItem();
        Item offHandItem = offHand.getItem();

        if (mainHandItem == BCCoreItems.mapLocation.get()) {
            renderMapLocation(mainHand);
        } else if (mainHandItem == BCCoreItems.markerConnector.get() || offHandItem == BCCoreItems.markerConnector.get()) {
            renderMarkerConnector(world, player);
        }

        DetachedRenderer.fromWorldOriginPost();

        Profiler.get().pop();
        Profiler.get().pop();
    }

    private static void renderMapLocation(@Nonnull ItemStack stack) {
        MapLocationType type = MapLocationType.getFromStack(stack);
        if (type == MapLocationType.SPOT) {
            Direction face = ItemMapLocation.getPointFace(stack);
            IBox box = ItemMapLocation.getPointBox(stack);
            if (box != null) {
                Vec3[][] vectors = MAP_LOCATION_POINT[face.ordinal()];
                Vec3 offset = new Vec3(box.min().getX(), box.min().getY(), box.min().getZ());
                for (Vec3[] vec : vectors) {
                    LaserData_BC8 laser = new LaserData_BC8(
                        BuildCraftLaserManager.STRIPES_WRITE, vec[0].add(offset), vec[1].add(offset), 1 / 16.0
                    );
                    LaserRenderer_BC8.renderLaserStatic(laser);
                }
            }

        } else if (type == MapLocationType.AREA) {

            IBox box = ItemMapLocation.getAreaBox(stack);
            LAST_RENDERED_MAP_LOC.reset();
            LAST_RENDERED_MAP_LOC.initialize(box);
            LaserBoxRenderer.renderLaserBoxStatic(LAST_RENDERED_MAP_LOC, BuildCraftLaserManager.STRIPES_WRITE, true);

        } else if (type == MapLocationType.PATH) {
            List<BlockPos> path = BCCoreItems.mapLocation.get().getPath(stack);
            if (path != null && path.size() > 1) {
                BlockPos last = null;
                for (BlockPos p : path) {
                    if (last == null) {
                        last = p;
                    }
                }
            }

            // TODO!
        } else if (type == MapLocationType.ZONE) {
            // TODO!
        }
    }

    private static void renderMarkerConnector(ClientLevel world, Player player) {
        ProfilerFiller profiler = Profiler.get();
        profiler.push("marker");
        for (MarkerCache<?> cache : MarkerCache.CACHES) {
            profiler.push(cache.name);
            renderMarkerCache(player, cache.getSubCache(world));
            profiler.pop();
        }
        profiler.pop();
    }

    private static void renderMarkerCache(Player player, MarkerSubCache<?> cache) {
        ProfilerFiller profiler = Profiler.get();
        profiler.push("compute");
        Set<LaserData_BC8> toRender = new HashSet<>();
        for (final BlockPos a : cache.getAllMarkers()) {
            for (final BlockPos b : cache.getValidConnections(a)) {
                if (a.asLong() > b.asLong()) {
                    // Only render each pair once
                    continue;
                }

                Vec3 start = VecUtil.convertCenter(a);
                Vec3 end = VecUtil.convertCenter(b);

                Vec3 startToEnd = end.subtract(start).normalize();
                Vec3 endToStart = start.subtract(end).normalize();
                start = start.add(VecUtil.scale(startToEnd, 0.125));
                end = end.add(VecUtil.scale(endToStart, 0.125));

                LaserType laserType = cache.getPossibleLaserType();
                if (laserType == null || isLookingAt(a, b, player)) {
                    laserType = BuildCraftLaserManager.MARKER_DEFAULT_POSSIBLE;
                }

                LaserData_BC8 data = new LaserData_BC8(laserType, start, end, 1 / 16.0);
                toRender.add(data);
            }
        }
        profiler.popPush("render");
        for (LaserData_BC8 laser : toRender) {
            LaserRenderer_BC8.renderLaserStatic(laser);
        }
        profiler.pop();
    }

    private static boolean isLookingAt(BlockPos from, BlockPos to, Player player) {
        return ItemMarkerConnector.doesInteract(from, to, player);
    }
}
