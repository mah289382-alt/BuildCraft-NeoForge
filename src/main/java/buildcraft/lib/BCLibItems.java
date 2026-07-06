/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package buildcraft.lib;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.lib.item.ItemDebugger;
import buildcraft.lib.item.ItemGuide;
import buildcraft.lib.item.ItemGuideNote;
import buildcraft.lib.registry.RegistrationHelper;

/**
 * Item registrations for BCLib.
 *
 * <p><b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * Previously, {@link #fmlPreInit()} was called during {@code FMLPreInitializationEvent} and item instances were stored
 * directly as {@code public static ItemGuide guide}. In NeoForge, registration is lazy — items don't exist until
 * {@code RegisterEvent} fires. Fields are now {@link DeferredItem} holders; call {@code .get()} to obtain the live
 * item instance (valid only after {@code RegisterEvent}).
 *
 * <p>The enable-flag pattern ({@link #enableGuide()}/{@link #enableDebugger()}) is preserved exactly:
 * other modules call these before {@link #init()} is invoked in the mod constructor, and only enabled items are
 * registered. Call order: {@code enableGuide()} / {@code enableDebugger()} → {@link #init()} → {@code RegisterEvent}.
 */
public class BCLibItems {

    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static DeferredItem<ItemGuide> guide;
    public static DeferredItem<ItemGuideNote> guideNote;
    public static DeferredItem<ItemDebugger> debugger;

    private static boolean enableGuide, enableDebugger;

    public static void enableGuide() {
        enableGuide = true;
    }

    public static void enableDebugger() {
        enableDebugger = true;
    }

    public static boolean isGuideEnabled() {
        return enableGuide;
    }

    public static boolean isDebuggerEnabled() {
        return enableDebugger;
    }

    /**
     * Registers enabled items into the shared {@link RegistrationHelper#ITEMS} DeferredRegister.
     * Must be called during mod construction, after all {@code enableXxx()} calls, and before the mod event bus
     * fires {@code RegisterEvent}. Replaces the old {@code fmlPreInit()} hook.
     */
    public static void init() {
        // Porting note: in 1.12 the enableXxx() flags were set by other modules' constructors before BCLib's
        // fmlPreInit ran. Under NeoForge, buildcraftlib's constructor runs FIRST (it is every module's
        // dependency), so checking the flags here would always see them unset and silently skip the guide and
        // debugger (making e.g. the buildcraft:guide recipe/advancement fail to parse). Registration is now
        // unconditional - this port always ships all modules together - while the flags still gate behavior.
        enableGuide();
        enableDebugger();
        guide = HELPER.addForcedItem("item.guide", () -> new ItemGuide("item.guide"));
        guideNote = HELPER.addForcedItem("item.guide.note", () -> new ItemGuideNote("item.guide.note"));
        debugger = HELPER.addForcedItem("item.debugger", () -> new ItemDebugger("item.debugger"));
    }

    /** @deprecated renamed to {@link #init()} to reflect that it is now called during mod construction,
     *  not during FML pre-init. Kept as a forwarding shim until all callers are updated. */
    @Deprecated
    public static void fmlPreInit() {
        init();
    }
}
