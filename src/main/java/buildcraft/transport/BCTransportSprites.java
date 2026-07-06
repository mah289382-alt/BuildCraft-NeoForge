/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import java.util.EnumMap;
import java.util.Locale;

import net.minecraft.world.item.DyeColor;
import net.minecraft.core.Direction;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;

import buildcraft.lib.client.sprite.SpriteHolderRegistry;
import buildcraft.lib.client.sprite.SpriteHolderRegistry.SpriteHolder;
import buildcraft.lib.misc.ColourUtil;

import buildcraft.transport.client.model.PipeModelCacheAll;
import buildcraft.transport.client.model.PipeModelCacheBase;
import buildcraft.transport.client.render.PipeFlowRendererItems;
import buildcraft.transport.pipe.behaviour.PipeBehaviourEmzuli.SlotIndex;

/** <b>Porting note:</b> {@code TextureStitchEvent.Pre}/{@code .Post} don't exist any more - confirmed (matching
 * {@code BCLibEventDist}'s own identical note) there is no Pre-stitch event at all in NeoForge; sprite membership
 * in the block atlas is asset/JSON-driven now (via {@code assets/<modid>/atlases/<name>.json}, or {@code
 * RegisterSpriteSourcesEvent} for registering whole new sprite-source *kinds*), not a runtime "register this
 * sprite" call. {@code TextureStitchEvent.Post} → {@code TextureAtlasStitchedEvent}; {@code event.getMap()} →
 * {@code event.getAtlas()}. {@code ModelBakeEvent} → {@code ModelEvent.BakingCompleted} (confirmed real rename).
 * Both fire on the mod-specific bus (not {@code NeoForge.EVENT_BUS}), so {@link #fmlPreInit} now takes the
 * {@code IEventBus} to wire them up explicitly, matching this port's established convention of never using
 * {@code @Mod.EventBusSubscriber}.
 * <p>
 * <b>Dropped, not ported - tracked together with the existing pipe-model-baking gap (see {@code
 * BCTransportModels}'s class javadoc):</b> the actual bodies of {@link #onTextureStitch}/{@link #onModelBake}
 * (originally {@code PipeModelCacheBase.generator.onTextureStitchPre(...)}/{@code PipeModelCacheAll
 * .clearModels()}/{@code PipeFlowRendererItems.onModelBake()}) all depend on {@code IPipeBaseModelGen}/{@code
 * PipeBaseModelGenStandard}/{@code PipeBaseModelGenConnected}, which are still typed around the removed 1.12
 * {@code TextureMap}/{@code TextureAtlasSprite} classes - a real, separate ~500-line rendering cluster, not
 * guessed at here. {@code SpriteHolderRegistry} itself (used by the rest of this file via {@code getHolder}) was
 * already ported to the real modern {@code TextureAtlas}-based API in an earlier pass and needs no further work
 * here. */
public class BCTransportSprites {
    public static final SpriteHolder EMPTY_FILTERED_BUFFER_SLOT;
    public static final SpriteHolder NOTHING_FILTERED_BUFFER_SLOT;
    public static final SpriteHolder PIPE_COLOUR, COLOUR_ITEM_BOX;
    public static final SpriteHolder PIPE_COLOUR_BORDER_OUTER;
    public static final SpriteHolder PIPE_COLOUR_BORDER_INNER;

    public static final SpriteHolder TRIGGER_POWER_REQUESTED;
    public static final SpriteHolder TRIGGER_ITEMS_TRAVERSING;
    public static final SpriteHolder TRIGGER_FLUIDS_TRAVERSING;

    public static final SpriteHolder[] ACTION_PIPE_COLOUR;
    public static final EnumMap<SlotIndex, SpriteHolder> ACTION_EXTRACTION_PRESET;
    private static final EnumMap<DyeColor, SpriteHolder> PIPE_SIGNAL_ON;
    private static final EnumMap<DyeColor, SpriteHolder> PIPE_SIGNAL_OFF;
    private static final EnumMap<Direction, SpriteHolder> ACTION_PIPE_DIRECTION;

    public static final SpriteHolder POWER_FLOW;
    public static final SpriteHolder POWER_FLOW_OVERLOAD;
    public static final SpriteHolder POWER_FLOW_RF;

    public static final SpriteHolder[] POWER_LIMIT;
    public static final SpriteHolder[] POWER_LIMIT_RF;

    static {
        EMPTY_FILTERED_BUFFER_SLOT = getHolder("gui/empty_filtered_buffer_slot");
        NOTHING_FILTERED_BUFFER_SLOT = getHolder("gui/nothing_filtered_buffer_slot");
        PIPE_COLOUR = getHolder("pipes/overlay_stained");
        COLOUR_ITEM_BOX = getHolder("pipes/colour_item_box");
        PIPE_COLOUR_BORDER_OUTER = getHolder("pipes/colour_border_outer");
        PIPE_COLOUR_BORDER_INNER = getHolder("pipes/colour_border_inner");

        ACTION_PIPE_COLOUR = new SpriteHolder[ColourUtil.COLOURS.length];
        for (DyeColor colour : ColourUtil.COLOURS) {
            ACTION_PIPE_COLOUR[colour.ordinal()] = getHolder("core", "items/paintbrush/" + colour.getName());
        }

        PIPE_SIGNAL_OFF = new EnumMap<>(DyeColor.class);
        PIPE_SIGNAL_ON = new EnumMap<>(DyeColor.class);

        for (DyeColor colour : ColourUtil.COLOURS) {
            String pre = "triggers/trigger_pipesignal_" + colour.getName().toLowerCase(Locale.ROOT) + "_";
            PIPE_SIGNAL_OFF.put(colour, getHolder(pre + "inactive"));
            PIPE_SIGNAL_ON.put(colour, getHolder(pre + "active"));
        }

        ACTION_EXTRACTION_PRESET = new EnumMap<>(SlotIndex.class);
        for (SlotIndex index : SlotIndex.VALUES) {
            ACTION_EXTRACTION_PRESET.put(index, getHolder("triggers/extraction_preset_" + index.colour.getName()));
        }

        ACTION_PIPE_DIRECTION = new EnumMap<>(Direction.class);
        for (Direction face : Direction.values()) {
            ACTION_PIPE_DIRECTION.put(face,
                getHolder("core", "triggers/trigger_dir_" + face.getName().toLowerCase(Locale.ROOT)));
        }

        POWER_FLOW = getHolder("pipes/power_flow");
        POWER_FLOW_OVERLOAD = getHolder("pipes/power_flow_overload");
        POWER_FLOW_RF = getHolder("pipes/rf_flow");

        POWER_LIMIT = new SpriteHolder[] {//
            getHolder("triggers/trigger_limiter_m256"),// 0 shift (100%)
            getHolder("triggers/trigger_limiter_m128"),// 1 shift (50%)
            getHolder("triggers/trigger_limiter_m64"),// 2 shift (25%)
            getHolder("triggers/trigger_limiter_m16"),// 3 shift (12.5%)
            getHolder("triggers/trigger_limiter_m8"),// 4 shift (6.25%)
            getHolder("triggers/trigger_limiter_m2"),// 5 shift (3.125%)
            getHolder("triggers/trigger_limiter_m0"),// 6 shift (0%)
        };

        POWER_LIMIT_RF = new SpriteHolder[] {//
            getHolder("triggers/trigger_rf_limiter_m256"),// 0 shift (100%)
            getHolder("triggers/trigger_rf_limiter_m128"),// 1 shift (50%)
            getHolder("triggers/trigger_rf_limiter_m64"),// 2 shift (25%)
            getHolder("triggers/trigger_rf_limiter_m16"),// 3 shift (12.5%)
            getHolder("triggers/trigger_rf_limiter_m8"),// 4 shift (6.25%)
            getHolder("triggers/trigger_rf_limiter_m2"),// 5 shift (3.125%)
            getHolder("triggers/trigger_rf_limiter_m0"),// 6 shift (0%)
        };

        TRIGGER_POWER_REQUESTED = getHolder("transport", "triggers/trigger_pipecontents_requestsenergy");
        TRIGGER_ITEMS_TRAVERSING = getHolder("transport", "triggers/trigger_pipecontents_containsitems");
        TRIGGER_FLUIDS_TRAVERSING = getHolder("transport", "triggers/trigger_pipecontents_containsfluids");
    }

    private static SpriteHolder getHolder(String loc) {
        return SpriteHolderRegistry.getHolder("buildcrafttransport:" + loc);
    }

    private static SpriteHolder getHolder(String module, String loc) {
        return SpriteHolderRegistry.getHolder("buildcraft" + module + ":" + loc);
    }

    public static void fmlPreInit(IEventBus modBus) {
        modBus.addListener(BCTransportSprites::onTextureStitch);
        modBus.addListener(BCTransportSprites::onModelBake);
    }

    /** Porting note: this TODO was stale - {@code PipeBaseModelGenStandard}/{@code PipeBaseModelGenConnected}
     * (the {@code IPipeBaseModelGen} family {@code PipeModelCacheBase.generator} points at) were already fully
     * ported to the real modern {@code TextureAtlas}/{@code TextureAtlasSprite} API in an earlier pass (see
     * {@code PipeBaseModelGenStandard}'s own class javadoc) - this listener just needed to actually call
     * {@code onTextureStitchPre} once per atlas rebuild, exactly like every other {@code SpriteHolder}-based
     * lookup in this codebase. Without it, {@code PipeBaseModelGenStandard#SPRITES} stayed permanently empty,
     * so any pipe item rendered via {@code ModelPipeItem} (wired up once the gate/lens/facade/pipe item icons
     * were registered) threw a NullPointerException in {@code ModelPipeItem#getSprite} the first time a pipe
     * item was actually drawn (e.g. sitting in a hotbar slot) - this is what crashed when loading an old world
     * with a pipe already in the hotbar. */

    public static void onTextureStitch(TextureAtlasStitchedEvent event) {
        // Porting note: this event fires once per atlas (particles, items, gui, shulker_boxes, blocks, ...),
        // not just once for "blocks" - without this check, onTextureStitchPre ran for every single one of
        // them and resolved every pipe texture identifier against whichever atlas fired most recently (blocks
        // is not stitched last), permanently leaving every pipe's sprite pointed at an unrelated atlas's own
        // missingno placeholder.
        if (!event.getAtlas().location().equals(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)) {
            return;
        }
        PipeModelCacheBase.generator.onTextureStitchPre(event.getAtlas());
        // Porting note: PipeModelCacheBase/PipeModelCacheAll bake BakedQuad lists into a Guava cache keyed by
        // sprite-bearing keys, but that cache never invalidates itself - repopulating SPRITES above means
        // nothing if a stale BakedQuad list (baked once, before this atlas finished stitching, against
        // whatever TextureAtlasSprite happened to be resolvable at that moment) is still sitting in the cache
        // and being returned for the exact same key on every later request. PipeModelCacheAll#clearModels
        // already existed but had zero callers anywhere in the codebase - this is what actually makes a
        // re-stitch visible in the rendered pipe.
        PipeModelCacheBase.clearModels();
        PipeModelCacheAll.clearModels();
    }


    public static void onModelBake(ModelEvent.BakingCompleted event) {
        PipeFlowRendererItems.onModelBake();
    }

    public static SpriteHolder getPipeSignal(boolean active, DyeColor colour) {
        return (active ? PIPE_SIGNAL_ON : PIPE_SIGNAL_OFF).get(colour);
    }

    public static SpriteHolder getPipeDirection(Direction face) {
        return ACTION_PIPE_DIRECTION.get(face);
    }
}
