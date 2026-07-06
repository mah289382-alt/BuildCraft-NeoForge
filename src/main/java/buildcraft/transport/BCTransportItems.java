/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport;

import java.util.function.Consumer;

import net.neoforged.neoforge.registries.DeferredItem;

import buildcraft.api.transport.pipe.PipeDefinition;

import buildcraft.lib.item.ItemBC_Neptune;
import buildcraft.lib.item.ItemPluggableSimple;
import buildcraft.lib.registry.RegistrationHelper;

import buildcraft.transport.item.ItemPipeHolder;
import buildcraft.transport.item.ItemWire;
import buildcraft.transport.pipe.PipeRegistry;

public class BCTransportItems {
    private static final RegistrationHelper HELPER = new RegistrationHelper();

    public static ItemBC_Neptune waterproof;

    public static ItemPipeHolder pipeStructure;

    public static ItemPipeHolder pipeItemWood;
    public static ItemPipeHolder pipeFluidWood;
    public static ItemPipeHolder pipePowerWood;
    public static ItemPipeHolder pipeRfWood;

    public static ItemPipeHolder pipeItemStone;
    public static ItemPipeHolder pipeFluidStone;
    public static ItemPipeHolder pipePowerStone;
    public static ItemPipeHolder pipeRfStone;

    public static ItemPipeHolder pipeItemCobble;
    public static ItemPipeHolder pipeFluidCobble;
    public static ItemPipeHolder pipePowerCobble;
    public static ItemPipeHolder pipeRfCobble;

    public static ItemPipeHolder pipeItemQuartz;
    public static ItemPipeHolder pipeFluidQuartz;
    public static ItemPipeHolder pipePowerQuartz;
    public static ItemPipeHolder pipeRfQuartz;

    public static ItemPipeHolder pipeItemGold;
    public static ItemPipeHolder pipeFluidGold;
    public static ItemPipeHolder pipePowerGold;
    public static ItemPipeHolder pipeRfGold;

    public static ItemPipeHolder pipeItemSandstone;
    public static ItemPipeHolder pipeFluidSandstone;
    public static ItemPipeHolder pipePowerSandstone;
    public static ItemPipeHolder pipeRfSandstone;

    public static ItemPipeHolder pipeItemIron;
    public static ItemPipeHolder pipeFluidIron;
    public static ItemPipeHolder pipePowerIron;
    public static ItemPipeHolder pipeRfIron;

    public static ItemPipeHolder pipeItemDiamond;
    public static ItemPipeHolder pipeFluidDiamond;
    public static ItemPipeHolder pipePowerDiamond;
    public static ItemPipeHolder pipeRfDiamond;

    public static ItemPipeHolder pipeItemDiaWood;
    public static ItemPipeHolder pipeFluidDiaWood;
    public static ItemPipeHolder pipePowerDiaWood;
    public static ItemPipeHolder pipeRfDiaWood;

    public static ItemPipeHolder pipeItemClay;
    public static ItemPipeHolder pipeFluidClay;

    public static ItemPipeHolder pipeItemVoid;
    public static ItemPipeHolder pipeFluidVoid;

    public static ItemPipeHolder pipeItemObsidian;
    public static ItemPipeHolder pipeFluidObsidian;

    public static ItemPipeHolder pipeItemLapis;
    public static ItemPipeHolder pipeItemDaizuli;
    public static ItemPipeHolder pipeItemEmzuli;
    public static ItemPipeHolder pipeItemStripes;

    public static ItemPluggableSimple plugBlocker;
    public static ItemPluggableSimple plugPowerAdaptor;

    public static ItemWire wire;

    // Porting note: RegistrationHelper#addItem(String, Supplier<I>) needs a tag id and a factory, returning a
    // DeferredItem<I> rather than the item instance directly. These fields stay plain (not-yet-DeferredItem) -
    // DeferredItem#get() is only safe once the DeferredRegister's RegisterEvent has actually fired - calling it
    // synchronously here in preInit() (invoked from the mod constructor, well before that event) would throw
    // the exact NPE this class's own javadoc documents. So the DeferredItems are held in these private temps
    // and resolved into the plain fields later, in init() (called from FMLCommonSetupEvent, after registration).
    // The ~50 pipe item fields above use a different approach (see makePipeItem's own porting note) since
    // their construction itself - not just .get() - has to be deferred (ItemPipeHolder needs a live, registered
    // Block in its own constructor).
    private static DeferredItem<ItemBC_Neptune> deferredWaterproof;
    private static DeferredItem<ItemPluggableSimple> deferredPlugBlocker;
    private static DeferredItem<ItemPluggableSimple> deferredPlugPowerAdaptor;
    private static DeferredItem<ItemWire> deferredWire;

    public static void preInit() {
        deferredWaterproof = HELPER.addItem("item.waterproof", () -> new ItemBC_Neptune("item.waterproof"));

        makePipeItem(BCTransportPipes.structure, item -> pipeStructure = item);

        // Register them in order of type -- item, fluid, power
        makePipeItem(BCTransportPipes.woodItem, item -> pipeItemWood = item);
        makePipeItem(BCTransportPipes.cobbleItem, item -> pipeItemCobble = item);
        makePipeItem(BCTransportPipes.stoneItem, item -> pipeItemStone = item);
        makePipeItem(BCTransportPipes.quartzItem, item -> pipeItemQuartz = item);
        makePipeItem(BCTransportPipes.ironItem, item -> pipeItemIron = item);
        makePipeItem(BCTransportPipes.goldItem, item -> pipeItemGold = item);
        makePipeItem(BCTransportPipes.clayItem, item -> pipeItemClay = item);
        makePipeItem(BCTransportPipes.sandstoneItem, item -> pipeItemSandstone = item);
        makePipeItem(BCTransportPipes.voidItem, item -> pipeItemVoid = item);
        makePipeItem(BCTransportPipes.obsidianItem, item -> pipeItemObsidian = item);
        makePipeItem(BCTransportPipes.diamondItem, item -> pipeItemDiamond = item);
        makePipeItem(BCTransportPipes.diaWoodItem, item -> pipeItemDiaWood = item);
        makePipeItem(BCTransportPipes.lapisItem, item -> pipeItemLapis = item);
        makePipeItem(BCTransportPipes.daizuliItem, item -> pipeItemDaizuli = item);
        makePipeItem(BCTransportPipes.emzuliItem, item -> pipeItemEmzuli = item);
        makePipeItem(BCTransportPipes.stripesItem, item -> pipeItemStripes = item);

        makePipeItem(BCTransportPipes.woodFluid, item -> pipeFluidWood = item);
        makePipeItem(BCTransportPipes.cobbleFluid, item -> pipeFluidCobble = item);
        makePipeItem(BCTransportPipes.stoneFluid, item -> pipeFluidStone = item);
        makePipeItem(BCTransportPipes.quartzFluid, item -> pipeFluidQuartz = item);
        makePipeItem(BCTransportPipes.goldFluid, item -> pipeFluidGold = item);
        makePipeItem(BCTransportPipes.ironFluid, item -> pipeFluidIron = item);
        makePipeItem(BCTransportPipes.clayFluid, item -> pipeFluidClay = item);
        makePipeItem(BCTransportPipes.sandstoneFluid, item -> pipeFluidSandstone = item);
        makePipeItem(BCTransportPipes.voidFluid, item -> pipeFluidVoid = item);
        makePipeItem(BCTransportPipes.diamondFluid, item -> pipeFluidDiamond = item);
        makePipeItem(BCTransportPipes.diaWoodFluid, item -> pipeFluidDiaWood = item);
        // pipeFluidObsidian = makePipeItem(BCTransportPipes.obsidianFluid);

        makePipeItem(BCTransportPipes.woodPower, item -> pipePowerWood = item);
        makePipeItem(BCTransportPipes.cobblePower, item -> pipePowerCobble = item);
        makePipeItem(BCTransportPipes.stonePower, item -> pipePowerStone = item);
        makePipeItem(BCTransportPipes.quartzPower, item -> pipePowerQuartz = item);
        makePipeItem(BCTransportPipes.ironPower, item -> pipePowerIron = item);
        makePipeItem(BCTransportPipes.goldPower, item -> pipePowerGold = item);
        makePipeItem(BCTransportPipes.sandstonePower, item -> pipePowerSandstone = item);
        makePipeItem(BCTransportPipes.diamondPower, item -> pipePowerDiamond = item);
        makePipeItem(BCTransportPipes.diaWoodPower, item -> pipePowerDiaWood = item);

        if (!BCTransportConfig.disableRfPipe) {
            makePipeItem(BCTransportPipes.woodRf, item -> pipeRfWood = item);
            makePipeItem(BCTransportPipes.cobbleRf, item -> pipeRfCobble = item);
            makePipeItem(BCTransportPipes.stoneRf, item -> pipeRfStone = item);
            makePipeItem(BCTransportPipes.quartzRf, item -> pipeRfQuartz = item);
            makePipeItem(BCTransportPipes.ironRf, item -> pipeRfIron = item);
            makePipeItem(BCTransportPipes.goldRf, item -> pipeRfGold = item);
            makePipeItem(BCTransportPipes.sandstoneRf, item -> pipeRfSandstone = item);
            makePipeItem(BCTransportPipes.diamondRf, item -> pipeRfDiamond = item);
            makePipeItem(BCTransportPipes.diaWoodRf, item -> pipeRfDiaWood = item);
        }

        deferredPlugBlocker = HELPER.addItem("item.plug.blocker",
            () -> new ItemPluggableSimple("item.plug.blocker", BCTransportPlugs.blocker));
        deferredPlugPowerAdaptor = HELPER.addItem("item.plug.power_adaptor", () -> new ItemPluggableSimple(
            "item.plug.power_adaptor", BCTransportPlugs.powerAdaptor,
            ItemPluggableSimple.PIPE_BEHAVIOUR_ACCEPTS_RS_POWER));

        deferredWire = HELPER.addItem("item.wire", () -> new ItemWire("item.wire"));
    }

    /** Resolves the items registered via {@link RegistrationHelper#addItem} into their plain fields - must run
     * after the DeferredRegister's RegisterEvent has fired (i.e. from FMLCommonSetupEvent), not from preInit(). */
    public static void init() {
        waterproof = deferredWaterproof == null ? null : deferredWaterproof.get();
        plugBlocker = deferredPlugBlocker == null ? null : deferredPlugBlocker.get();
        plugPowerAdaptor = deferredPlugPowerAdaptor == null ? null : deferredPlugPowerAdaptor.get();
        wire = deferredWire == null ? null : deferredWire.get();
    }

    // Porting note: ItemPipeHolder instances are now constructed lazily by PipeRegistry, only once their item
    // RegisterEvent has actually fired (see PipeRegistry#createItemForPipe's own porting note) - the result is
    // delivered via assignTo once that happens, rather than as a direct return value. Every one of these ~50
    // call sites below just assigns straight into a plain static field, and every real consumer of those
    // fields (recipe/model/tooltip code, all triggered by later events or gameplay - confirmed by surveying
    // every BCTransportItems.pipeXxx reference in the codebase) already runs after that point regardless.
    public static void makePipeItem(PipeDefinition def, Consumer<ItemPipeHolder> assignTo) {
        PipeRegistry.INSTANCE.createItemForPipe(def, item -> assignTo.accept((ItemPipeHolder) item));
    }
}
