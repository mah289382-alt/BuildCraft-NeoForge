/*
 * Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package buildcraft.lib;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import buildcraft.api.registry.BuildCraftRegistryManager;

import buildcraft.lib.client.guide.GuideManager;
import buildcraft.lib.config.DetailedConfigOption;
import buildcraft.lib.client.guide.GuidePageRegistry;
import buildcraft.lib.client.reload.LibConfigChangeListener;
import buildcraft.lib.client.render.DetachedRenderer;
import buildcraft.lib.client.render.DetachedRenderer.RenderMatrixType;
import buildcraft.lib.client.render.MarkerRenderer;
import buildcraft.lib.debug.DebugRenderHelper;
import buildcraft.lib.gui.config.GuiConfigManager;
import buildcraft.lib.script.ReloadableRegistryManager;

/**
 * Sided proxy for BCLib: common base + ClientProxy / ServerProxy inner classes.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code @SidedProxy} is gone — replaced by a {@link FMLEnvironment#getDist()} ternary in the static field
 *       initializer. Safe: ternary is evaluated at runtime, so JVM only loads {@code ClientProxy} on the client.</li>
 *   <li>{@code IGuiHandler} is gone — GUI containers now use {@code MenuType} / {@code AbstractContainerMenu}.
 *       {@code getServerGuiElement}/{@code getClientGuiElement} are stubbed with TODOs.</li>
 *   <li>{@code MessageContext} is from the old network system; {@link #getPlayerForContext(Object)} is stubbed
 *       until {@code MessageManager} is ported to the NeoForge payload/channel API.</li>
 *   <li>{@code getLoadedResourcePackFiles()} is stubbed — resource-pack file API changed significantly.</li>
 * </ul>
 */
public abstract class BCLibProxy {

    private static final BCLibProxy PROXY = createProxy();

    private static BCLibProxy createProxy() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? new ClientProxy() : new ServerProxy();
    }

    public static BCLibProxy getProxy() {
        return PROXY;
    }

    // -------------------------------------------------------------------------
    // Lifecycle — renamed from fmlPreInit/fmlInit/fmlPostInit
    // -------------------------------------------------------------------------

    void init() {
        // Porting note: MessageManager is now the real (wrapper-payload-backed) implementation - these are
        // the same registrations 1.12 made, minus the Side parameter (side split is handled by which dist
        // registers a handler: ClientProxy adds the client-only handlers below).
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.MessageUpdateTile.class, buildcraft.lib.net.MessageUpdateTile.HANDLER);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.MessageContainer.class, buildcraft.lib.net.MessageContainer.HANDLER);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.MessageMarker.class);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.cache.MessageObjectCacheRequest.class,
            buildcraft.lib.net.cache.MessageObjectCacheRequest.HANDLER);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.cache.MessageObjectCacheResponse.class);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.MessageDebugRequest.class, buildcraft.lib.net.MessageDebugRequest.HANDLER);
        buildcraft.lib.net.MessageManager.registerMessageClass(buildcraft.api.BCModules.LIB,
            buildcraft.lib.net.MessageDebugResponse.class);
    }

    void commonSetup() {}

    void postInit() {}

    /** Porting note: 1.12's reload listeners were registered directly against {@code
     * Minecraft.getResourceManager()} from {@link #postInit()} ({@code FMLLoadCompleteEvent}, which fires after
     * {@code Minecraft}'s own resource manager has already sealed its listener list into an immutable
     * collection - throws {@code UnsupportedOperationException} on add). The modern hook is the dedicated
     * {@code AddClientReloadListenersEvent} (a mod-bus event, fired before that list is sealed) - see {@code
     * ClientProxy}'s override. No-op on the server (resource reload listeners are a client-only concept). */
    void registerReloadListeners(net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) {}

    /** Porting note: see {@code GuideManager}'s own porting note - its content generation builds ItemStacks,
     * which throws "Components not bound yet" if triggered by the very first (startup-time) resource reload.
     * Deferred to here instead (a {@code ServerStartingEvent} listener, registered unconditionally on both
     * dists - this proxy hook is what actually branches client/server), since by the time a server/world
     * session is starting, registries are unquestionably fully bound. No-op on the server (the guide book is a
     * client-only feature). */
    void onServerStarting() {}

    /** @deprecated renamed to {@link #init()}. */
    @Deprecated public void fmlPreInit() { init(); }
    /** @deprecated renamed to {@link #commonSetup()}. */
    @Deprecated public void fmlInit() { commonSetup(); }
    /** @deprecated renamed to {@link #postInit()}. */
    @Deprecated public void fmlPostInit() { postInit(); }

    // -------------------------------------------------------------------------
    // Level / player utilities
    // -------------------------------------------------------------------------

    public Level getClientWorld() { return null; }

    public Player getClientPlayer() { return null; }

    /** Returns the player for a network message context ({@link buildcraft.lib.net.MessageContext}). */
    public Player getPlayerForContext(Object ctx) {
        if (ctx instanceof buildcraft.lib.net.MessageContext messageContext) {
            return messageContext.getPlayer();
        }
        return null;
    }

    public void addScheduledTask(Level level, Runnable task) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().execute(task);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> T getServerTile(T tile) {
        return tile;
    }

    public InputStream getStreamForIdentifier(Identifier identifier) throws IOException {
        return null;
    }

    public abstract File getGameDirectory();

    public Iterable<File> getLoadedResourcePackFiles() {
        return Collections.emptyList();
    }

    // -------------------------------------------------------------------------
    // GUI stubs — replaced by MenuType / AbstractContainerMenu system
    // -------------------------------------------------------------------------

    /** @deprecated IGuiHandler gone. TODO: port to MenuType + AbstractContainerMenu. */
    @Deprecated
    public Object getServerGuiElement(int id, Player player, Level level, int x, int y, int z) { return null; }

    /** @deprecated IGuiHandler gone. TODO: port to MenuType + Screen. */
    @Deprecated
    public Object getClientGuiElement(int id, Player player, Level level, int x, int y, int z) { return null; }

    // =========================================================================
    // ServerProxy
    // =========================================================================

    @SuppressWarnings("unused")
    public static class ServerProxy extends BCLibProxy {
        @Override
        public File getGameDirectory() {
            var server = ServerLifecycleHooks.getCurrentServer();
            return server != null ? server.getServerDirectory().toFile() : new File(".");
        }
    }

    // =========================================================================
    // ClientProxy
    // =========================================================================

    @SuppressWarnings("unused")

    public static class ClientProxy extends BCLibProxy {

        @Override
        void init() {
            super.init();

            ReloadableRegistryManager manager = ReloadableRegistryManager.RESOURCE_PACKS;
            BuildCraftRegistryManager.managerResourcePacks = manager;
            manager.registerRegistry(GuidePageRegistry.INSTANCE);

            DetachedRenderer.INSTANCE.addRenderer(RenderMatrixType.FROM_WORLD_ORIGIN, MarkerRenderer.INSTANCE);
            DetachedRenderer.INSTANCE.addRenderer(RenderMatrixType.FROM_WORLD_ORIGIN, DebugRenderHelper.INSTANCE);

            BCLibSprites.fmlPreInitClient();
            BCLibConfig.configChangeListeners.add(LibConfigChangeListener.INSTANCE);

            // Client-only handlers - the 1.12 Side.CLIENT registrations.
            buildcraft.lib.net.MessageManager.setHandler(buildcraft.lib.net.MessageMarker.class,
                buildcraft.lib.net.MessageMarker.HANDLER);
            buildcraft.lib.net.MessageManager.setHandler(buildcraft.lib.net.cache.MessageObjectCacheResponse.class,
                buildcraft.lib.net.cache.MessageObjectCacheResponse.HANDLER);
            buildcraft.lib.net.MessageManager.setHandler(buildcraft.lib.net.MessageDebugResponse.class,
                buildcraft.lib.net.MessageDebugResponse.HANDLER);
        }

        @Override
        void postInit() {
            super.postInit();
            GuiConfigManager.loadFromConfigFile();
        }

        @Override
        void registerReloadListeners(net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) {
            if (BCLibItems.isGuideEnabled()) {
                event.addListener(Identifier.fromNamespaceAndPath("buildcraftlib", "guide"), GuideManager.INSTANCE);
            }
            event.addListener(Identifier.fromNamespaceAndPath("buildcraftlib", "detailed_config"),
                DetailedConfigOption.ReloadListener.INSTANCE);
        }

        @Override
        void onServerStarting() {
            if (BCLibItems.isGuideEnabled()) {
                GuideManager.INSTANCE.onRegistriesReady();
            }
        }

        @Override
        public Level getClientWorld() {
            return net.minecraft.client.Minecraft.getInstance().level;
        }

        @Override
        public Player getClientPlayer() {
            return net.minecraft.client.Minecraft.getInstance().player;
        }

        @Override
        public Player getPlayerForContext(Object ctx) {
            Player player = super.getPlayerForContext(ctx);
            return player != null ? player : getClientPlayer();
        }

        @Override
        public void addScheduledTask(Level level, Runnable task) {
            if (level instanceof net.minecraft.client.multiplayer.ClientLevel) {
                net.minecraft.client.Minecraft.getInstance().execute(task);
            } else {
                super.addScheduledTask(level, task);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends BlockEntity> T getServerTile(T tile) {
            if (tile != null && tile.hasLevel()) {
                Level level = tile.getLevel();
                if (level != null && level.isClientSide()
                        && net.minecraft.client.Minecraft.getInstance().isSingleplayer()) {
                    var server = ServerLifecycleHooks.getCurrentServer();
                    if (server == null) return tile;
                    ServerLevel serverLevel = server.getLevel(level.dimension());
                    if (serverLevel == null) return tile;
                    BlockEntity atServer = serverLevel.getBlockEntity(tile.getBlockPos());
                    if (atServer == null) return tile;
                    if (atServer.getClass() == tile.getClass()) return (T) atServer;
                }
            }
            return tile;
        }

        @Override
        public File getGameDirectory() {
            return net.minecraft.client.Minecraft.getInstance().gameDirectory;
        }

        @Override
        public Iterable<File> getLoadedResourcePackFiles() {
            // TODO: port resource-pack file discovery.
            // Old: reflected into AbstractResourcePack to get File — ObfuscationReflectionHelper no longer needed
            // since Mojang mappings give readable names. Modern API: PackRepository.getAvailablePacks() → Pack.open().
            // Needed for GuideBookRegistry to find guide pages in resource packs.
            return Collections.emptyList();
        }

        @Override
        public InputStream getStreamForIdentifier(Identifier identifier) throws IOException {
            var resource = net.minecraft.client.Minecraft.getInstance()
                .getResourceManager().getResource(identifier);
            return resource.isPresent() ? resource.get().open() : null;
        }

        @Override
        public Object getClientGuiElement(int id, Player player, Level level, int x, int y, int z) {
            // TODO: port GuideBook / GuideNote to MenuType + Screen.
            // Old: id==0 → GuiGuide (book screen), id==1 → GuiGuideNote (note screen)
            return null;
        }
    }
}
