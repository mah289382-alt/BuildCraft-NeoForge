package buildcraft.core.tile;

import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import buildcraft.api.tiles.ITickable;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import buildcraft.api.mj.IMjConnector;
import buildcraft.api.mj.IMjReceiver;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.mj.MjCapabilityHelper;
import buildcraft.api.tiles.IDebuggable;

import buildcraft.lib.misc.LocaleUtil;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.core.BCCoreBlocks;

public class TilePowerConsumerTester extends TileBC_Neptune implements ITickable, IMjReceiver, IDebuggable {

    private long lastReceived;
    private long nextTickReceived;
    private long lastTickReceived;
    private long totalReceived;

    public TilePowerConsumerTester(BlockPos pos, BlockState state) {
        this(BCCoreBlocks.TILE_POWER_TESTER.get(), pos, state);
    }

    public TilePowerConsumerTester(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        MjCapabilityHelper mjCaps = new MjCapabilityHelper(this);
        caps.addProvider(mjCaps);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        lastReceived = input.getLongOr("last", 0L);
        nextTickReceived = input.getLongOr("nt", 0L);
        lastTickReceived = input.getLongOr("lt", 0L);
        totalReceived = input.getLongOr("total", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("last", lastReceived);
        output.putLong("nt", nextTickReceived);
        output.putLong("lt", lastTickReceived);
        output.putLong("total", totalReceived);
    }

    // ITickable

    @Override
    public void update() {
        lastTickReceived = nextTickReceived;
        nextTickReceived = 0;
    }

    // IMjReceiver

    @Override
    public boolean canConnect(@Nonnull IMjConnector other) {
        return true;
    }

    @Override
    public long getPowerRequested() {
        return 100000 * MjAPI.MJ;
    }

    @Override
    public long receivePower(long microJoules, boolean simulate) {
        if (!simulate) {
            lastReceived = microJoules;
            nextTickReceived += microJoules;
            totalReceived += microJoules;
        }
        return 0;
    }

    // IDebuggable

    @Override
    public void getDebugInfo(List<String> left, List<String> right, Direction side) {
        left.add("");
        left.add("Last received = " + LocaleUtil.localizeMj(lastReceived));
        left.add("Tick received = " + LocaleUtil.localizeMj(lastTickReceived));
        left.add("Total received = " + LocaleUtil.localizeMj(totalReceived));
    }
}
