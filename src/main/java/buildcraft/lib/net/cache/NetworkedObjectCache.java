/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.lib.net.cache;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.Queue;
import java.util.function.Supplier;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import buildcraft.api.core.BCDebugging;
import buildcraft.api.core.BCLog;

import buildcraft.lib.net.MessageManager;
import buildcraft.lib.net.PacketBufferBC;

/** Provides a way of defining a cache of *some object* that will be sent from server to every client (when they are
 * needed). Each object has a specific integer ID.
 * <p>
 * This class is NOT thread safe -- the client view may ONLY be used on the client thread, and the server view may ONLY
 * be used the server thread.
 * <p>
 * Note that all custom instances should be added to {@link BuildCraftObjectCaches#registerCache(NetworkedObjectCache)},
 * in order to work properly */
public abstract class NetworkedObjectCache<T> {

    static final boolean DEBUG_LOG = BCDebugging.shouldDebugLog("lib.net.cache");
    static final boolean DEBUG_CPLX = BCDebugging.shouldDebugComplex("lib.net.cache");

    // Porting note: the default object used to be constructed eagerly and stored directly, but
    // NetworkedFluidStackCache's real default (new FluidStack(Fluids.WATER, ...)) touches the fluid's registry
    // Holder#components() during construction - which throws "Components not bound yet" if that construction
    // happens too early (this cache is built from BuildCraftObjectCaches's static fields, triggered during mod
    // construction, well before NeoForge finishes binding registry components). Deferring to a Supplier means
    // the real object is only built on first actual access (during real gameplay/networking), long after
    // registries are bound.
    /** Supplies the default object -- used at the client in case the object hasn't been sent to the client yet. */
    private final Supplier<T> defaultObjectSupplier;

    private final Int2ObjectMap<T> serverIdToObject = new Int2ObjectOpenHashMap<>();
    /** Server side map of the object to its integer ID. Inverse of {@link #serverIdToObject} */
    private final Object2IntMap<T> serverObjectToId = createObject2IntMap();

    /** The ID for the next stored object. */
    private int serverCurrentId = 0;

    /** The list of cached client-side objects. */
    private final Int2ObjectMap<Link> clientObjects = new Int2ObjectOpenHashMap<>();
    /** The list of all links that are currently unknown. */
    private final Queue<Link> clientUnknowns = new LinkedList<>();

    private final ServerView serverView = new ServerView();
    private final ClientView clientView = new ClientView();

    public NetworkedObjectCache(Supplier<T> defaultObjectSupplier) {
        this.defaultObjectSupplier = defaultObjectSupplier;
        serverObjectToId.defaultReturnValue(-1);
    }

    protected abstract Object2IntMap<T> createObject2IntMap();

    // Public API

    /** @return The server view of this cache. */
    public ServerView server() {
        if (DEBUG_LOG) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && !server.isSameThread()) {
                throw new IllegalStateException("");
            }
        }
        return serverView;
    }

    /** @return The client view of this cache. */
    public ClientView client() {
        if (DEBUG_LOG) {
            if (!Minecraft.getInstance().isSameThread()) {
                throw new IllegalStateException("");
            }
        }
        return clientView;
    }

    /** The server view of the cache. */
    public class ServerView {
        private ServerView() {}

        /** Stores the given object in this cache, returning its ID.
         *
         * @param value The object to store
         * @return The id that maps back to the canonicalized version of the value. */
        public int store(T value) {
            return serverStore(value);
        }

        /** Gets the ID for the given object, or -1 if this was not stored in the cache.
         *
         * @param value The value to get an id for
         * @return The id, or -1 if not stored. */
        public int getId(T value) {
            return serverGetId(value);
        }
    }

    /** The client view of the cache. */
    public class ClientView {
        private ClientView() {}

        /** @param id The id of the given object.
         * @return A link to the stored object. */
        public Link retrieve(int id) {
            return clientRetrieve(id);
        }
    }

    /** Defines a link to a cached object (on the client). */
    public class Link implements Supplier<T> {

        /** The stored, cached value. */
        T actual;

        /** The id of this value. */
        final int id;

        Link(int id) {
            this.id = id;
        }

        @Override
        public T get() {
            return actual == null ? defaultObjectSupplier.get() : actual;
        }

        public boolean hasBeenReceived() {
            return actual != null;
        }
    }

    // Abstract overridable methods

    /** Writes the specified object out to the buffer.
     *
     * @param obj The object to write.
     * @param buffer The buffer to write into. */
    protected abstract void writeObject(T obj, PacketBufferBC buffer);

    /** Reads the specified object from the buffer.
     *
     * @param buffer The buffer to read from
     * @return The read object. */
    protected abstract T readObject(PacketBufferBC buffer) throws IOException;

    /** @return The name of this cache to be used in debug messages. */
    protected String getCacheName() {
        return getClass().getSimpleName();
    }

    // Internal logic

    private int serverStore(T object) {
        int current = serverObjectToId.getInt(object);
        if (current == -1) {
            int id = serverCurrentId++;
            T copy = copyOf(object);
            serverObjectToId.put(copy, id);
            serverIdToObject.put(id, copy);
            if (DEBUG_CPLX) {
                String toString;
                if (copy instanceof FluidStack fluid) {
                    toString = BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
                } else {
                    toString = copy.toString();
                }
                BCLog.logger.info("[lib.net.cache] The cache " + getNameAndId() + " stored #" + id + " as " + toString);
            }
            return id;
        } else {
            return current;
        }
    }

    protected abstract T copyOf(T object);

    private int serverGetId(T object) {
        return serverObjectToId.getInt(object);
    }

    private Link clientRetrieve(int id) {
        Link current = clientObjects.get(id);
        if (current == null) {
            if (DEBUG_CPLX) {
                BCLog.logger.info("[lib.net.cache] The cache " + getNameAndId() + " tried to retrieve #" + id
                    + " for the first time");
            }
            current = new Link(id);
            clientUnknowns.add(current);
            clientObjects.put(id, current);
        }
        return current;
    }

    /** Used by {@link MessageObjectCacheRequest#HANDLER} to write the actual object out. */
    void writeObjectServer(int id, PacketBufferBC buffer) {
        T obj = serverIdToObject.get(id);
        writeObject(obj, buffer);
    }

    /** Used by {@link MessageObjectCacheResponse#HANDLER} to read an object in.
     *
     * @param id The object id.
     * @param buffer The packet buffer to read from.
     * @throws IOException if reading fails. */
    void readObjectClient(int id, PacketBufferBC buffer) throws IOException {
        Link link = clientRetrieve(id);
        link.actual = readObject(buffer);
        if (DEBUG_CPLX) {
            T read = link.actual;
            String toString;
            if (read instanceof FluidStack fluid) {
                toString = BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
            } else {
                toString = read.toString();
            }
            BCLog.logger
                .info("[lib.net.cache] The cache " + getNameAndId() + " just received #" + id + " as " + toString);
        }
    }

    final String getNameAndId() {
        return "(" + BuildCraftObjectCaches.CACHES.indexOf(this) + " = " + getCacheName() + ")";
    }

    void onClientWorldTick() {
        int[] ids = new int[clientUnknowns.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = clientUnknowns.remove().id;
        }
        if (ids.length > 0) {
            if (DEBUG_CPLX) {
                BCLog.logger
                    .info("[lib.net.cache] The cache " + getNameAndId() + " requests ID's " + Arrays.toString(ids));
            }
            MessageManager.sendToServer(new MessageObjectCacheRequest(this, ids));
        }
    }

    void onClientJoinServer() {
        clientObjects.clear();
        clientUnknowns.clear();
    }
}
