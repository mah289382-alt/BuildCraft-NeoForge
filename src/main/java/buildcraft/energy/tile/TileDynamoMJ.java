package buildcraft.energy.tile;

import java.io.IOException;

import javax.annotation.Nonnull;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import buildcraft.api.tiles.ITickable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import buildcraft.api.enums.EnumPowerStage;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.mj.MjBattery;
import buildcraft.api.mj.MjCapabilityHelper;
import buildcraft.api.transport.pipe.IItemPipe;

import buildcraft.lib.BCLibConfig;
import buildcraft.lib.block.VanillaRotationHandlers;
import buildcraft.lib.engine.IEngineLikeForLedger;
import buildcraft.lib.misc.CapUtil;
import buildcraft.lib.misc.EntityUtil;
import buildcraft.lib.misc.NBTUtilBC;
import buildcraft.lib.misc.collect.OrderedEnumMap;
import buildcraft.lib.misc.data.ModelVariableData;
import buildcraft.lib.mj.MjBatteryReceiver;
import buildcraft.lib.net.MessageContext;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.net.Side;
import buildcraft.lib.tile.TileBC_Neptune;
import buildcraft.lib.tile.item.ItemHandlerManager.EnumAccess;
import buildcraft.lib.tile.item.ItemHandlerSimple;

import buildcraft.energy.BCEnergyGuis;

public class TileDynamoMJ extends TileBC_Neptune implements ITickable, IEngineLikeForLedger {

    public static final int MAX_RF = 10_000;
    public static final long MAX_MJ = 1000 * MjAPI.MJ;

    public static final double HEAT_RATE = 0.06;
    public static final double COOLDOWN_RATE = 0.01;

    public static final double MIN_HEAT = 20;
    public static final double IDEAL_HEAT = 100;
    public static final double MAX_HEAT = 250;

    private final MjBattery mjBattery;
    private final MjBatteryReceiver mjConnector;
    private final MjCapabilityHelper mjCaps;
    private final Rf rf = new Rf();
    int currentRF;
    public final ItemHandlerSimple invUpgrades;

    protected double heat = MIN_HEAT;// TODO: sync gui data
    /** Increments from 0 to 1. Above 0.5 all of the held power is emitted. */
    private float progress, lastProgress;
    private int progressPart = 0;

    protected EnumPowerStage powerStage = EnumPowerStage.BLUE;
    protected Direction currentDirection = Direction.UP;

    public long currentOutput;// TODO: sync gui data
    public boolean isRedstonePowered = false;
    protected boolean isPumping = false;

    /** The model variables, used to keep track of the various state-based variables. */
    public final ModelVariableData clientModelData = new ModelVariableData();

    public TileDynamoMJ(BlockPos pos, BlockState state) {
        this(buildcraft.energy.BCEnergyBlocks.TILE_MJ_DYNAMO.get(), pos, state);
    }

    public TileDynamoMJ(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        mjBattery = new MjBattery(MAX_MJ);
        mjConnector = new MjBatteryReceiver(mjBattery);
        mjCaps = new MjCapabilityHelper(mjConnector);
        invUpgrades = itemManager.addInvHandler(
            "upgrades", 4, this::isValidUpgrade, 1, EnumAccess.NONE
        );
    }

    // TileEngineBase_BC8

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag directionTag = new CompoundTag();
        directionTag.put("value", NBTUtilBC.writeEnum(currentDirection));
        output.store("currentDirection", CompoundTag.CODEC, directionTag);
        output.putBoolean("isRedstonePowered", isRedstonePowered);
        output.putDouble("heat", heat);
        output.putFloat("progress", progress);
        output.putInt("progressPart", progressPart);
        output.putInt("currentRF", currentRF);
        output.store("mj", CompoundTag.CODEC, mjBattery.serializeNBT());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        currentDirection = NBTUtilBC.readEnum(
            input.read("currentDirection", CompoundTag.CODEC).orElseGet(CompoundTag::new).get("value"),
            Direction.class
        );
        if (currentDirection == null) {
            currentDirection = Direction.UP;
        }
        isRedstonePowered = input.getBooleanOr("isRedstonePowered", false);
        heat = input.getDoubleOr("heat", 0.0);
        progress = input.getFloatOr("progress", 0.0F);
        progressPart = input.getIntOr("progressPart", 0);
        currentRF = input.getIntOr("currentRF", 0);
        mjBattery.deserializeNBT(input.read("mj", CompoundTag.CODEC).orElseGet(CompoundTag::new));
    }

    @Override
    public void readPayload(int id, PacketBufferBC buffer, Side side, MessageContext ctx) throws IOException {
        super.readPayload(id, buffer, side, ctx);
        if (side == Side.CLIENT) {
            if (id == NET_RENDER_DATA) {
                isPumping = buffer.readBoolean();
                currentDirection = buffer.readEnumValue(Direction.class);
                powerStage = buffer.readEnumValue(EnumPowerStage.class);
                progress = buffer.readFloat();
            } else if (id == NET_GUI_DATA || id == NET_GUI_TICK) {
                heat = buffer.readFloat();
                currentOutput = buffer.readLong();
                currentRF = buffer.readInt();
                mjBattery.readFromBuffer(buffer);
            }
        }
    }

    @Override
    public void writePayload(int id, PacketBufferBC buffer, Side side) {
        super.writePayload(id, buffer, side);
        if (side == Side.SERVER) {
            if (id == NET_RENDER_DATA) {
                buffer.writeBoolean(isPumping);
                buffer.writeEnumValue(currentDirection);
                buffer.writeEnumValue(powerStage);
                buffer.writeFloat(progress);
            } else if (id == NET_GUI_DATA || id == NET_GUI_TICK) {
                buffer.writeFloat((float) heat);
                buffer.writeLong(currentOutput);
                buffer.writeInt(currentRF);
                mjBattery.writeToBuffer(buffer);
            }
        }
    }

    public InteractionResult attemptRotation() {
        OrderedEnumMap<Direction> possible = VanillaRotationHandlers.ROTATE_FACING;
        Direction current = currentDirection;
        for (int i = 0; i < 6; i++) {
            current = possible.next(current);
            if (isFacingReceiver(current)) {
                if (currentDirection != current) {
                    currentDirection = current;
                    // makeTileCache();
                    sendNetworkUpdate(NET_RENDER_DATA);
                    redrawBlock();
                    level.updateNeighborsAt(getBlockPos(), level.getBlockState(getBlockPos()).getBlock());
                    return InteractionResult.SUCCESS;
                }
                return InteractionResult.FAIL;
            }
        }
        return InteractionResult.FAIL;
    }

    private boolean isFacingReceiver(Direction dir) {
        return getReceiverToPower(dir) != null;
    }

    protected final boolean canChain() {
        return getMaxChainLength() > 0;
    }

    /** @return The number of additional engines that this engine can send power through. */
    protected int getMaxChainLength() {
        return 3;
    }

    public void rotateIfInvalid() {
        if (currentDirection != null && isFacingReceiver(currentDirection)) {
            return;
        }
        attemptRotation();
        if (currentDirection == null) {
            currentDirection = Direction.UP;
        }
    }

    @Override
    public void onPlacedBy(LivingEntity placer, ItemStack stack) {
        super.onPlacedBy(placer, stack);
        currentDirection = null;// Force rotateIfInvalid to always attempt to rotate
        rotateIfInvalid();
    }

    protected Biome getBiome() {
        // TODO: Cache this!
        return level.getBiome(getBlockPos()).value();
    }

    /** @return The heat of the current biome, in celsius. */
    protected float getBiomeHeat() {
        Biome biome = getBiome();
        float temp = biome.getBaseTemperature();
        return Math.max(0, Math.min(30, temp * 15f));
    }

    public double getPowerLevel() {
        return currentRF / (double) MAX_RF;
    }

    protected EnumPowerStage computePowerStage() {
        double heatLevel = getHeatLevel();
        if (heatLevel < 0.25f) return EnumPowerStage.BLUE;
        else if (heatLevel < 0.5f) return EnumPowerStage.GREEN;
        else if (heatLevel < 0.75f) return EnumPowerStage.YELLOW;
        else if (heatLevel < 0.85f) return EnumPowerStage.RED;
        else return EnumPowerStage.OVERHEAT;
    }

    @Override
    public final EnumPowerStage getPowerStage() {
        if (!level.isClientSide()) {
            EnumPowerStage newStage = computePowerStage();

            if (powerStage != newStage) {
                powerStage = newStage;
                sendNetworkUpdate(NET_RENDER_DATA);
            }
        }

        return powerStage;
    }

    public double getHeatLevel() {
        return (heat - MIN_HEAT) / (MAX_HEAT - MIN_HEAT);
    }

    public double getIdealHeatLevel() {
        return heat / IDEAL_HEAT;
    }

    @Override
    public double getHeat() {
        return heat;
    }

    public double getPistonSpeed() {
        switch (getPowerStage()) {
            case BLUE:
                return 0.04;
            case GREEN:
                return 0.05;
            case YELLOW:
                return 0.06;
            case RED:
                return 0.07;
            default:
                return 0;
        }
    }

    @Override
    public void onNeighbourBlockChanged(Block block, BlockPos nehighbour) {
        super.onNeighbourBlockChanged(block, nehighbour);
        isRedstonePowered = level.hasNeighborSignal(getBlockPos());
    }

    @Override
    public void update() {
        deltaManager.tick();
        if (cannotUpdate()) return;

        boolean overheat = getPowerStage() == EnumPowerStage.OVERHEAT;

        if (level.isClientSide()) {
            lastProgress = progress;

            if (isPumping) {
                progress += getPistonSpeed();

                if (progress >= 1) {
                    progress = 0;
                }
            } else if (progress > 0) {
                progress -= 0.01f;
            }
            clientModelData.tick();
            return;
        }

        if (!isRedstonePowered) {
            if (currentRF > 0) {
                currentRF--;
            }
            if (currentRF < 0) {
                currentRF = 0;
            }
        }

        updateHeatLevel();
        getPowerStage();

        EnergyHandler receiver = getReceiverToPower(currentDirection);
        if (progressPart != 0) {
            progress += getPistonSpeed();

            if (progress > 0.5 && progressPart == 1) {
                progressPart = 2;
            } else if (progress >= 1) {
                progress = 0;
                progressPart = 0;
            }
        } else if (isRedstonePowered && isActive()) {
            if (getPowerToExtract(false) > 0) {
                progressPart = 1;
                setPumping(true);
            } else {
                setPumping(false);
            }
        } else {
            setPumping(false);
        }

        if (isRedstonePowered && isActive()) {
            sendPower(receiver);
        } else {
            currentOutput = 0;
        }

        if (!overheat) {
            burn();
        }

        markChunkDirty();
    }

    private int getPowerToExtract(boolean doExtract) {
        EnergyHandler receiver = getReceiverToPower(currentDirection);
        if (receiver == null) {
            return 0;
        }

        return extractPower(0, receiver.getCapacityAsInt() - receiver.getAmountAsInt(), doExtract);
    }

    private void sendPower(EnergyHandler receiver) {
        if (receiver != null) {
            int extracted = getPowerToExtract(false);
            if (extracted > 0) {
                int received;
                try (Transaction tx = Transaction.openRoot()) {
                    received = receiver.insert(extracted, tx);
                    tx.commit();
                }
                extractPower(received, received, true);
            }
        }
    }

    // Uncomment out for constant power
    // public float getActualOutput() {
    // float heatLevel = getIdealHeatLevel();
    // return getCurrentOutput() * heatLevel;
    // }

    public boolean isActive() {
        return true;
    }

    protected final void setPumping(boolean isActive) {
        if (this.isPumping == isActive) {
            return;
        }

        this.isPumping = isActive;
        sendNetworkUpdate(NET_RENDER_DATA);
    }

    public void addPower(int rf) {
        currentRF += rf;

        if (getPowerStage() == EnumPowerStage.OVERHEAT) {
            // TODO: turn engine off
            // worldObj.createExplosion(null, xCoord, yCoord, zCoord, explosionRange(), true);
            // worldObj.setBlockToAir(xCoord, yCoord, zCoord);
        }

        if (currentRF > MAX_RF) {
            currentRF = MAX_RF;
        }
    }

    public int extractPower(int min, int max, boolean doExtract) {
        if (currentRF < min) {
            return 0;
        }

        int actualMax;

        if (max > maxPowerExtracted()) {
            actualMax = maxPowerExtracted();
        } else {
            actualMax = max;
        }

        if (actualMax < min) {
            return 0;
        }

        int extracted;

        if (currentRF >= actualMax) {
            extracted = actualMax;

            if (doExtract) {
                currentRF -= actualMax;
            }
        } else {
            extracted = currentRF;

            if (doExtract) {
                currentRF = 0;
            }
        }

        return extracted;
    }

    public final boolean isPoweredTile(BlockEntity tile, Direction side) {
        if (tile == null) return false;
        if (tile.getClass() == getClass()) {
            TileDynamoMJ other = (TileDynamoMJ) tile;
            return other.currentDirection == currentDirection;
        }
        return getReceiverToPower(tile, side) != null;
    }

    /** @deprecated Replaced with {@link #getReceiverToPower(Direction)}. */
    @Deprecated
    public EnergyHandler getReceiverToPower(BlockEntity tile, Direction side) {
        if (tile == null) return null;
        // Porting note: EnergyHandler has no canReceive()-equivalent ("the only way to know if a handler will
        // accept [energy] is to try to insert it" - per its own javadoc) - any non-null handler is returned,
        // and callers already only act on it via real insert attempts that naturally return 0 if it can't
        // accept anything.
        return CapUtil.getCapability(tile, CapabilityEnergy.ENERGY, side.getOpposite());
    }

    public EnergyHandler getReceiverToPower(Direction side) {
        TileDynamoMJ engine = this;
        BlockEntity next = null;

        for (int len = 0; len <= getMaxChainLength(); len++) {
            next = engine.getNeighbourTile(side);

            if (next == null) {
                return null;
            }

            if (next.getClass() == getClass()) {
                if (side != ((TileDynamoMJ) next).currentDirection) {
                    return null;
                }
            }

            if (next instanceof TileDynamoMJ) {
                if (next.getClass() != getClass()) {
                    return null;
                }
                engine = (TileDynamoMJ) next;
            } else {
                break;
            }
        }

        if (next == null || next instanceof TileDynamoMJ) {
            return null;
        }

        return CapUtil.getCapability(next, CapabilityEnergy.ENERGY, side.getOpposite());
    }

    @Override
    public <T> T getCapability(@Nonnull Capability<T> capability, Direction facing) {
        if (facing == currentDirection) {
            if (CapabilityEnergy.ENERGY == capability) {
                return capability.cast(rf);
            } else {
                return super.getCapability(capability, facing);
            }
        } else {
            T cap = mjCaps.getCapability(capability, facing);
            return cap != null ? cap : super.getCapability(capability, facing);
        }
    }

    public int maxPowerExtracted() {
        return MAX_RF / 10;
    }

    public int getRf() {
        return currentRF;
    }

    @Override
    public boolean isEngineOn() {
        return isPumping;
    }

    @Override
    public long getCurrentMjOutput() {
        if (currentRF > 0) {
            return getMjPerTick();
        } else {
            return 0;
        }
    }

    @Override
    public long getMjStored() {
        return mjBattery.getStored();
    }

    // DynamoRF specific

    protected boolean isValidUpgrade(int slot, ItemStack stack) {
        Item item = stack.getItem();
        return TileEngineRF.RF_UPGRADE.containsKey(item);
    }

    @Override
    public boolean onActivated(
        Player player, InteractionHand hand, Direction side, float hitX, float hitY, float hitZ
    ) {
        ItemStack current = player.getItemInHand(hand).copy();
        if (super.onActivated(player, hand, side, hitX, hitY, hitZ)) {
            return true;
        }
        if (!current.isEmpty()) {
            if (EntityUtil.getWrenchHand(player) != null) {
                return false;
            }
            if (current.getItem() instanceof IItemPipe) {
                return false;
            }
        }
        if (!level.isClientSide()) {
            BCEnergyGuis.DYNAMO_MJ.openGUI(player, getBlockPos());
        }
        return true;
    }

    public long getMjPerTick() {
        long value = MjAPI.MJ * 4;
        for (int slot = 0; slot < invUpgrades.getSlots(); slot++) {
            ItemStack stack = invUpgrades.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Long add = TileEngineRF.RF_UPGRADE.get(stack.getItem());
            if (add != null) {
                value += add;
            }
        }
        return value;
    }

    public int getRfGenerationRate() {

        final long mjPerTick = getMjPerTick();
        long mjPerRf = BCLibConfig.mjRfConversion.mjPerRf;

        return (int) (mjPerTick / mjPerRf);
    }

    protected void burn() {
        long mjStored = mjBattery.getStored();
        if (mjStored <= 0) {
            return;
        }

        if (isRedstonePowered) {

            long mjPerRf = BCLibConfig.mjRfConversion.mjPerRf;
            int genRf = getRfGenerationRate();

            int maxRf = (int) Math.min(genRf, mjStored / mjPerRf);

            if (maxRf <= 0) {
                return;
            }

            if (currentRF + maxRf >= MAX_RF) {
                return;
            }

            if (mjBattery.extractPower(maxRf * mjPerRf)) {
                currentOutput = maxRf;
                addPower(maxRf);
                heat += HEAT_RATE;
                if (heat >= 200) {
                    heat = 200;
                }
            }
        }
    }

    public void updateHeatLevel() {

        if (heat > MIN_HEAT) {
            heat -= COOLDOWN_RATE;
        }

        if (heat <= MIN_HEAT) {
            heat = MIN_HEAT;
        }

        getPowerStage();
    }

    public int getCurrentOutput() {
        if (currentRF > 0) {
            return (int) (getMjPerTick() / BCLibConfig.mjRfConversion.mjPerRf);
        } else {
            return 0;
        }
    }

    public int getCurrentRF() {
        return currentRF;
    }

    public Direction getCurrentDirection() {
        return currentDirection;
    }

    /** <b>Porting note:</b> previously implemented the deprecated-for-removal {@code IEnergyStorage}. Migrated
     * to {@link EnergyHandler}. */
    private class Rf implements EnergyHandler {

        @Override
        public long getAmountAsLong() {
            return currentRF;
        }

        @Override
        public long getCapacityAsLong() {
            return MAX_RF;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            int maxExtract = Math.min(amount, currentRF);
            if (maxExtract <= 0) {
                return 0;
            }
            currentRF -= maxExtract;
            return maxExtract;
        }
    }


    public float getProgressClient(float partialTicks) {
        float last = lastProgress;
        float now = progress;
        if (last > 0.5 && now < 0.5) {
            // we just returned
            now += 1;
        }
        float interp = last * (1 - partialTicks) + now * partialTicks;
        return interp % 1;
    }
}
