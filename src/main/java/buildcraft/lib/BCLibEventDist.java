/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import buildcraft.api.registry.EventBuildCraftReload;
import buildcraft.api.tiles.IDebuggable;

import buildcraft.lib.client.guide.GuideManager;
import buildcraft.lib.client.model.ModelHolderRegistry;
import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.debug.BCAdvDebugging;
import buildcraft.lib.debug.ClientDebuggables;
import buildcraft.lib.item.ItemDebugger;
import buildcraft.lib.marker.MarkerCache;
import buildcraft.lib.misc.FakePlayerProvider;
import buildcraft.lib.misc.MessageUtil;
import buildcraft.lib.net.cache.BuildCraftObjectCaches;

/**
 * Game event bus subscriber for BCLib.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code EntityJoinWorldEvent} → {@code EntityJoinLevelEvent}; {@code event.getWorld()} → {@code event.getLevel()}</li>
 *   <li>{@code WorldEvent.Unload} → {@code LevelEvent.Unload}</li>
 *   <li>{@code ServerLevel} → {@code ServerLevel}; {@code ServerPlayer} → {@code ServerPlayer}</li>
 *   <li>{@code @SideOnly(Side.CLIENT)} → {@code @OnlyIn(Dist.CLIENT)}</li>
 *   <li>{@code Minecraft.getInstance()} → {@code Minecraft.getInstance()}</li>
 *   <li>{@code HitResult} → {@code HitResult}; {@code sideHit} → {@code ((BlockHitResult) hit).getDirection()}</li>
 *   <li>{@code ServerTickEvent} reorganised — use {@code ServerTickEvent.Post} for post-tick logic</li>
 *   <li>{@code ClientTickEvent} → {@code net.neoforged.neoforge.event.tick.ClientTickEvent.Post}</li>
 *   <li>Texture/model events moved to <b>mod bus</b> ({@code IModBusEvent}):
 *       {@code TextureAtlasStitchedEvent} (has no Pre subclass in NeoForge), {@code ModelEvent.BakingCompleted}.
 *       These must be registered via {@code modBus.addListener(BCLibEventDist::textureStitchPost)} etc.
 *       in the BCLib constructor — <b>NOT</b> via game bus {@code NeoForge.EVENT_BUS.register()}.</li>
 *   <li>{@code ClientConnectedToServerEvent} → {@code ClientPlayerNetworkEvent.LoggingIn} on game bus.</li>
 * </ul>
 *
 * <p>Texture/model and render event handlers are <b>TODO stubs</b> pending port of the client-render
 * subsystem ({@code SpriteHolderRegistry}, {@code ModelHolderRegistry}, {@code FluidRenderer},
 * {@code LaserRenderer_BC8}, {@code ModelVariableData}, {@code DetachedRenderer}, {@code ReloadManager}).
 */
public enum BCLibEventDist {
    INSTANCE;

    // =========================================================================
    // Game bus — server-side and common
    // =========================================================================

    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof ServerPlayer playerMP) {
            // Delay sending join messages to player as it makes it work when in single-player
            MessageUtil.doDelayedServer(() -> MarkerCache.onPlayerJoinWorld(playerMP));
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        // LevelEvent.getLevel() returns LevelAccessor; cast to Level for MarkerCache
        if (event.getLevel() instanceof net.minecraft.world.level.Level level) {
            MarkerCache.onWorldUnload(level);
        }
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            FakePlayerProvider.INSTANCE.unloadWorld(serverLevel);
        }
    }

    @SubscribeEvent

    public static void onReloadFinish(EventBuildCraftReload.FinishLoad event) {
        GuideManager.INSTANCE.onRegistryReload(event);
    }

    @SubscribeEvent

    public static void onClientJoinServer(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        // Was ClientConnectedToServerEvent (Forge) — fires on client when player connects to any server/world.
        // NeoForge equivalent: ClientPlayerNetworkEvent.LoggingIn on game bus, client-side only.
        BuildCraftObjectCaches.onClientJoinServer();
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        BCAdvDebugging.INSTANCE.onServerPostTick();
        MessageUtil.postServerTick();
    }

    // =========================================================================
    // Game bus — client tick
    // =========================================================================

    @SubscribeEvent

    public static void clientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        BuildCraftObjectCaches.onClientTick();
        MessageUtil.postClientTick();
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player != null && ItemDebugger.isShowDebugInfo(player)) {
            HitResult mouseOver = mc.hitResult;
            if (mouseOver != null && mouseOver.getType() == HitResult.Type.BLOCK) {
                BlockHitResult blockHit = (BlockHitResult) mouseOver;
                IDebuggable debuggable = ClientDebuggables.getDebuggableObject(blockHit);
                if (debuggable instanceof BlockEntity tile) {
                    // TODO: MessageManager.sendToServer(new MessageDebugRequest(tile.getBlockPos(), blockHit.getDirection()));
                    // Stubbed until network system is ported (see network-system-changes.md)
                } else if (debuggable instanceof Entity) {
                    // TODO: Support entities!
                }
            }
        }
    }

    // =========================================================================
    // Mod bus events — texture / model / render (register on modBus, not NeoForge.EVENT_BUS)
    // =========================================================================

    // NOTE: The following methods handle mod-bus events. textureStitchPost/modelBake are registered in BCLib's
    // constructor (modBus.addListener(BCLibEventDist::textureStitchPost) etc., since they aren't @SubscribeEvent
    // methods - see the comment there for why). renderWorldLast is still unregistered (RenderLevelStageEvent is
    // a game-bus event, not a mod-bus one - that one needs NeoForge.EVENT_BUS.addListener instead, not yet
    // wired up since DetachedRenderer itself isn't ported yet either).


    public static void textureStitchPost(net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent event) {
        // This event fires once per atlas (particles, gui, chest, signs, ... and blocks). All BC sprites live
        // in the block atlas; resolving against any other atlas rebinds every holder to that atlas's missing
        // sprite (whichever atlas stitches last wins), which broke lasers, triggers and gate sprites.
        if (!net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS.equals(event.getAtlas().location())) {
            return;
        }
        // Note: There is no Pre event in NeoForge - sprite *registration* is now done via
        // RegisterSpriteSourcesEvent or atlas JSON files (assets/<modid>/atlases/<name>.json), so
        // SpriteHolderRegistry's "Pre" step (clearing cached references) and "Post" step (re-resolving them
        // from the now-finished atlas) both happen here, back to back, off this one event.
        SpriteHolderRegistry.onTextureStitchPre(event.getAtlas());
        SpriteHolderRegistry.onTextureStitchPost();
        FluidRenderer.onTextureStitchPost();
        // ModelHolderRegistry's variable models (e.g. ModelHeatExchange's static geometry) resolve their own
        // textures by sprite lookup while (re)loading, so this also has to wait until the atlas is ready -
        // same reasoning as the SpriteHolderRegistry calls above. Must run before ModelEvent.ModifyBakingResult
        // listeners (e.g. BCFactoryModels#onModelBake) that consume those models' baked quads.
        ModelHolderRegistry.onTextureStitchPre();
    }


    public static void modelBake(net.neoforged.neoforge.client.event.ModelEvent.BakingCompleted event) {
        // TODO: SpriteHolderRegistry.exportTextureMap();
        // TODO: LaserRenderer_BC8.clearModels();
        ModelHolderRegistry.onModelBake();
        // TODO: ModelVariableData.onModelBake();
    }


    public static void renderWorldLast(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentFeatures event) {
        // RenderLevelStageEvent IS on the game bus (not mod bus)
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;
        float partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        // TODO: DetachedRenderer.INSTANCE.renderWorldLastEvent(player, partialTicks);
    }
}
