package buildcraft.api.transport.pluggable;

import java.io.IOException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import buildcraft.lib.net.MessageContext;
import buildcraft.lib.net.Side;

import buildcraft.api.core.BlockFaceShape;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pipe.IPipeHolder.PipeMessageReceiver;

/**
 * <b>Porting note:</b> {@code Block}/{@code Entity}/{@code Player} → {@code Player},
 * {@code ItemStack} → {@code net.minecraft.world.item.ItemStack}, {@code CompoundTag} → {@code CompoundTag},
 * {@code PacketBuffer} → {@code FriendlyByteBuf}, {@code BlockRenderLayer} → local shim, {@code Direction} → {@code Direction},
 * {@code NonNullList}/{@code BlockPos} → {@code net.minecraft.core.*}, {@code AABB} → {@code AABB},
 * {@code HitResult} → {@code BlockHitResult}, {@code Explosion} → {@code net.minecraft.world.level.Explosion},
 * {@code BlockGetter} → {@code BlockGetter}, {@code Level} → {@code Level}, {@code Capability}/
 * {@code ICapabilityProvider} → local shims, {@code BlockFaceShape} → local shim
 * {@code buildcraft.api.core.BlockFaceShape}, {@code @OnlyIn(Dist.CLIENT)} → kept as local shim (network "Side" is
 * BuildCraft's own messaging concept, distinct from {@code Dist}). {@code BlockRenderLayer} (confirmed gone
 * entirely from this MC version via direct jar inspection) → the real modern equivalent,
 * {@code net.minecraft.client.renderer.chunk.ChunkSectionLayer} (see {@code PluggableModelKey}'s porting note
 * for the full explanation).
 */
public abstract class PipePluggable {
    public final PluggableDefinition definition;
    public final IPipeHolder holder;
    public final Direction side;

    public PipePluggable(PluggableDefinition definition, IPipeHolder holder, Direction side) {
        this.definition = definition;
        this.holder = holder;
        this.side = side;
    }

    public CompoundTag writeToNbt() {
        CompoundTag nbt = new CompoundTag();
        return nbt;
    }

    /** Writes the payload that will be passed into
     * {@link PluggableDefinition#loadFromBuffer(IPipeHolder, Direction, FriendlyByteBuf)} on the client. (This is called
     * on the server and sent to the client). Note that this will be called *instead* of write and read payload. */
    public void writeCreationPayload(FriendlyByteBuf buffer) {

    }

    public void writePayload(FriendlyByteBuf buffer, Side side) {

    }

    public void readPayload(FriendlyByteBuf buffer, Side side, MessageContext ctx) throws IOException {

    }

    public final void scheduleNetworkUpdate() {
        holder.scheduleNetworkUpdate(PipeMessageReceiver.PLUGGABLES[side.ordinal()]);
    }

    public void onTick() {}

    /** @return A bounding box that will be used for collisions and raytracing. */
    public abstract AABB getBoundingBox();

    /** @return True if the pipe cannot connect outwards (it is blocked), or False if this does not block the pipe. */
    public boolean isBlocking() {
        return false;
    }

    /** Gets the value of a specified capability key, or null if the given capability is not supported at the call time.
     * This is effectively {@link ICapabilityProvider}, but where
     * {@link ICapabilityProvider#hasCapability(Capability, Direction)} will return true when this returns a non-null
     * value. */
    public <T> T getCapability(@Nonnull Capability<T> cap) {
        return null;
    }

    /** Gets the {@link Capability} that is accessible from the pipe that this is attached to.
     *
     * @param cap
     * @return */
    public <T> T getInternalCapability(@Nonnull Capability<T> cap) {
        return null;
    }

    /** Called whenever this pluggable is removed from the pipe. */
    public void onRemove() {}

    /** @param toDrop A list containing all the items to drop (so you should add your items to this list) */
    public void addDrops(NonNullList<ItemStack> toDrop, int fortune) {
        ItemStack stack = getPickStack();
        if (!stack.isEmpty()) {
            toDrop.add(stack);
        }
    }

    /** Called whenever this pluggable is picked by the player (similar to Block.getPickBlock)
     *
     * @return The stack that should be picked, or ItemStack.EMPTY if no stack can be picked from this pluggable. */
    public ItemStack getPickStack() {
        return ItemStack.EMPTY;
    }

    public boolean onPluggableActivate(Player player, BlockHitResult trace, float hitX, float hitY, float hitZ) {
        return false;
    }

    @Nullable
    public PluggableModelKey getModelRenderKey(ChunkSectionLayer layer) {
        return null;
    }

    /** Called if the {@link IPluggableStaticBaker} returns quads with tint indexes set to
     * <code>data * 6 + key.side.ordinal()</code>. <code>"data"</code> is passed in here as <code>"tintIndex"</code>.
     *
     * @return The tint index to render the quad with, or -1 for default. */

    public int getBlockColor(int tintIndex) {
        return -1;
    }

    /** PipePluggable version of
     * {@link Block#canBeConnectedTo(BlockGetter, BlockPos, Direction)}. */
    public boolean canBeConnected() {
        return false;
    }

    /** PipePluggable version of
     * {@link net.minecraft.world.level.block.state.BlockState#isFaceSturdy(BlockGetter, BlockPos, Direction)} */
    public boolean isSideSolid() {
        return false;
    }

    /** PipePluggable version of {@link Block#getExplosionResistance(net.minecraft.world.level.block.state.BlockState, BlockGetter, BlockPos, Explosion)} */
    public float getExplosionResistance(@Nullable Entity exploder, Explosion explosion) {
        return 0;
    }

    public boolean canConnectToRedstone(@Nullable Direction to) {
        return false;
    }

    /** PipePluggable version of
     * {@link net.minecraft.world.level.block.state.BlockState#getBlockSupportShape(BlockGetter, BlockPos)} */
    public BlockFaceShape getBlockFaceShape() {
        return BlockFaceShape.UNDEFINED;
    }

    public void onPlacedBy(Player player) {

    }
}
