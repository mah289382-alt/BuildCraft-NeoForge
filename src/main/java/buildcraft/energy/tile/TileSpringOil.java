package buildcraft.energy.tile;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.authlib.GameProfile;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;

import buildcraft.api.tiles.IDebuggable;

import buildcraft.lib.misc.AdvancementUtil;

import buildcraft.core.tile.ITileOilSpring;

import buildcraft.energy.BCEnergyBlocks;

// We don't extend TileBC here because we have no need for any of its functions.
//
// Porting note: net.minecraft.world.level.block.entity is @NullMarked (JSpecify) upstream, but this codebase
// doesn't use JSpecify annotations elsewhere - adopting it project-wide is out of scope for this port, so the
// resulting "override doesn't repeat the @NullMarked contract" nags on loadAdditional/saveAdditional are
// suppressed here rather than mixing annotation systems for just this one class (same choice already made for
// Tank/ItemHandlerSimple).
@SuppressWarnings("NullableProblems")
public class TileSpringOil extends BlockEntity implements IDebuggable, ITileOilSpring {

    private static final Identifier ADVANCEMENT_PUMP_LARGE_OIL_WELL = Identifier.parse("buildcraftfactory:black_gold");

    private final Map<GameProfile, PlayerPumpInfo> pumpProgress = new ConcurrentHashMap<>();

    public TileSpringOil(BlockPos pos, BlockState state) {
        this(BCEnergyBlocks.TILE_SPRING_OIL.get(), pos, state);
    }

    public TileSpringOil(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** An approximation of the total number of oil source blocks in the oil spring. The actual number will be less than
     * this, so this is taken as an approximation.
     * <p>
     * Note that this SHOULD NEVER be set! (Except by the generator, and readFromNbt) */
    public int totalSources;

    @Override
    public void onPumpOil(GameProfile profile, BlockPos oilPos) {
        if (profile == null) {
            return;
        }
        PlayerPumpInfo info = pumpProgress.computeIfAbsent(profile, PlayerPumpInfo::new);
        info.lastPumpTick = getLevel().getGameTime();
        info.sourcesPumped++;

        if (info.sourcesPumped >= totalSources * 7 / 8) {
            if (oilPos.equals(getBlockPos().above())) {
                AdvancementUtil.unlockAdvancement(profile.id(), ADVANCEMENT_PUMP_LARGE_OIL_WELL);
            }
        }
    }

    /** <b>Porting note:</b> {@code BlockEntity#readFromNBT(CompoundTag)}/{@code writeToNBT(CompoundTag)}
     * (1.12.2) -&gt; {@code loadAdditional(ValueInput)}/{@code saveAdditional(ValueOutput)} (renamed, and {@code
     * CompoundTag}-typed access replaced by the typed {@code ValueInput}/{@code ValueOutput} read/write API) -
     * the existing {@code CompoundTag}-based {@code pumpProgress} serialization is kept as-is, just wrapped via
     * {@code output.store(key, CompoundTag.CODEC, tag)}/{@code input.read(key, CompoundTag.CODEC)} (same pattern
     * already used elsewhere in this port, e.g. {@code TileBuilder}). */
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        totalSources = input.getIntOr("totalSources", 0);
        input.read("pumpProgress", CompoundTag.CODEC).ifPresent(tag -> {
            ListTag list = tag.getListOrEmpty("list");
            for (int i = 0; i < list.size(); i++) {
                PlayerPumpInfo info = new PlayerPumpInfo(list.getCompoundOrEmpty(i));
                pumpProgress.put(info.profile, info);
            }
        });
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("totalSources", totalSources);
        ListTag list = new ListTag();
        for (PlayerPumpInfo info : pumpProgress.values()) {
            list.add(info.writeToNbt());
        }
        CompoundTag pumpProgressTag = new CompoundTag();
        pumpProgressTag.put("list", list);
        output.store("pumpProgress", CompoundTag.CODEC, pumpProgressTag);
    }

    @Override
    public void getDebugInfo(List<String> left, List<String> right, Direction side) {
        left.add("totalSources = " + totalSources);
        boolean added = false;
        for (PlayerPumpInfo info : pumpProgress.values()) {
            if (!added) {
                left.add("Player Progress:");
                added = true;
            }
            left.add("  " + info.profile.name() + " = " + info.sourcesPumped + " ( "
                + (getLevel().getGameTime() - info.lastPumpTick) / 20 + "s )");
        }
    }

    static class PlayerPumpInfo {
        final GameProfile profile;
        long lastPumpTick = -1;
        int sourcesPumped = 0;

        public PlayerPumpInfo(GameProfile profile) {
            this.profile = profile;
        }

        /** <b>Porting note:</b> {@code NbtUtils.readGameProfileFromNBT}/{@code writeGameProfile} (1.12.2) don't
         * exist anymore - {@code GameProfile} is a plain record now ({@code id()}/{@code name()}), so its two
         * fields are stored/read directly instead (via {@link UUIDUtil#CODEC} for the UUID half). */
        public PlayerPumpInfo(CompoundTag nbt) {
            String name = nbt.getStringOr("profileName", "");
            UUID id = UUIDUtil.CODEC.parse(NbtOps.INSTANCE, nbt.get("profileId")).result()
                .orElseGet(() -> UUIDUtil.createOfflinePlayerUUID(name));
            profile = new GameProfile(id, name);
            lastPumpTick = nbt.getLongOr("lastPumpTick", 0L);
            sourcesPumped = nbt.getIntOr("sourcesPumped", 0);
        }

        public CompoundTag writeToNbt() {
            CompoundTag nbt = new CompoundTag();
            nbt.put("profileId", UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, profile.id()).getOrThrow());
            nbt.putString("profileName", profile.name());
            nbt.putLong("lastPumpTick", lastPumpTick);
            nbt.putInt("sourcesPumped", sourcesPumped);
            return nbt;
        }
    }
}
