/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.silicon.plug;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import buildcraft.api.core.BlockFaceShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Explosion;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import buildcraft.api.BCModules;
import buildcraft.api.facades.FacadeType;
import buildcraft.api.facades.IFacade;
import buildcraft.api.facades.IFacadePhasedState;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pluggable.PipePluggable;
import buildcraft.api.transport.pluggable.PluggableDefinition;
import buildcraft.api.transport.pluggable.PluggableModelKey;

import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.net.PacketBufferBC;

import buildcraft.silicon.BCSiliconItems;
import buildcraft.silicon.client.model.key.KeyPlugFacade;
import buildcraft.transport.client.model.key.KeyPlugBlocker;

public class PluggableFacade extends PipePluggable implements IFacade {

    private static final AABB[] BOXES = new AABB[6];

    static {
        double ll = 0 / 16.0;
        double lu = 2 / 16.0;
        double ul = 14 / 16.0;
        double uu = 16 / 16.0;

        double min = 0 / 16.0;
        double max = 16 / 16.0;

        BOXES[Direction.DOWN.get3DDataValue()] = new AABB(min, ll, min, max, lu, max);
        BOXES[Direction.UP.get3DDataValue()] = new AABB(min, ul, min, max, uu, max);
        BOXES[Direction.NORTH.get3DDataValue()] = new AABB(min, min, ll, max, max, lu);
        BOXES[Direction.SOUTH.get3DDataValue()] = new AABB(min, min, ul, max, max, uu);
        BOXES[Direction.WEST.get3DDataValue()] = new AABB(ll, min, min, lu, max, max);
        BOXES[Direction.EAST.get3DDataValue()] = new AABB(ul, min, min, uu, max, max);
    }

    public static final int SIZE = 2;
    public final FacadeInstance states;
    public final boolean isSideSolid;
    public final BlockFaceShape blockFaceShape;
    public int activeState;

    public PluggableFacade(PluggableDefinition definition, IPipeHolder holder, Direction side, FacadeInstance states) {
        super(definition, holder, side);
        this.states = states;
        isSideSolid = states.areAllStatesSolid(side);
        blockFaceShape = states.getBlockFaceShape(side);
    }

    public PluggableFacade(PluggableDefinition def, IPipeHolder holder, Direction side, CompoundTag nbt) {
        super(def, holder, side);
        if (nbt.contains("states") && !nbt.contains("facade")) {
            ListTag tagStates = nbt.getListOrEmpty("states");
            if (!tagStates.isEmpty()) {
                boolean isHollow = tagStates.getCompoundOrEmpty(0).getBooleanOr("isHollow", false);
                CompoundTag tagFacade = new CompoundTag();
                tagFacade.put("states", tagStates);
                tagFacade.putBoolean("isHollow", isHollow);
                nbt.put("facade", tagFacade);
            }
        }
        this.states = FacadeInstance.readFromNbt(nbt.getCompoundOrEmpty("facade"));
        activeState = MathUtil.clamp(nbt.getIntOr("activeState", 0), 0, states.phasedStates.length - 1);
        isSideSolid = states.areAllStatesSolid(side);
        blockFaceShape = states.getBlockFaceShape(side);
    }

    @Override
    public CompoundTag writeToNbt() {
        CompoundTag nbt = super.writeToNbt();
        nbt.put("facade", states.writeToNbt());
        nbt.putInt("activeState", activeState);
        return nbt;
    }

    // Networking

    public PluggableFacade(PluggableDefinition def, IPipeHolder holder, Direction side, FriendlyByteBuf buffer) {
        super(def, holder, side);
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        states = FacadeInstance.readFromBuffer(buf);
        isSideSolid = buf.readBoolean();
        blockFaceShape = buf.readEnumValue(BlockFaceShape.class);
    }

    @Override
    public void writeCreationPayload(FriendlyByteBuf buffer) {
        PacketBufferBC buf = PacketBufferBC.asPacketBufferBc(buffer);
        states.writeToBuffer(buf);
        buf.writeBoolean(isSideSolid);
        buf.writeEnumValue(blockFaceShape);
    }

    // Pluggable methods

    @Override
    public AABB getBoundingBox() {
        return BOXES[side.get3DDataValue()];
    }

    @Override
    public boolean isBlocking() {
        return !isHollow();
    }

    @Override
    public boolean canBeConnected() {
        return !isHollow();
    }

    @Override
    public boolean isSideSolid() {
        return isSideSolid;
    }

    @Override
    public float getExplosionResistance(@Nullable Entity exploder, Explosion explosion) {
        BlockState state = states.phasedStates[activeState].stateInfo.state;
        return state.getBlock()
            .getExplosionResistance(state, holder.getPipeWorld(), holder.getPipePos(), explosion);
    }

    @Override
    public BlockFaceShape getBlockFaceShape() {
        return blockFaceShape;
    }

    @Override
    public ItemStack getPickStack() {
        return BCSiliconItems.plugFacade.get().createItemStack(states);
    }

    /** <b>Porting note:</b> {@code net.minecraft.util.BlockRenderLayer} - confirmed by direct jar inspection
     * (it's only present in unrelated 1.12.2 reference caches, not anywhere in the real NeoForge 26.1.2
     * classpath) - doesn't exist in this MC version at all. The real modern equivalent, confirmed by reading the
     * decompiled {@code BakedQuad.MaterialInfo}/{@code ModelBlockRenderer} sources, is {@code
     * net.minecraft.client.renderer.chunk.ChunkSectionLayer} (see {@code PluggableModelKey}'s porting note) -
     * applied across the whole {@code PipePluggable}/{@code PluggableModelKey}/{@code KeyPlugFacade} chain this
     * file depends on directly. {@code Block#getBlockLayer()} (used below to decide whether the copied block
     * renders translucent) has no single-property modern equivalent either - rendering is per-quad/per-material
     * now, not per-block - so {@link #isTranslucent} resolves the block's real {@code BlockStateModel} (same
     * lookup chain established in {@code PlugBakerFacade}) and checks whether any of its parts carry {@code
     * BakedQuad.FLAG_TRANSLUCENT}, which is the real source the old per-block layer assignment was itself
     * derived from. */
    @Override
    public PluggableModelKey getModelRenderKey(ChunkSectionLayer layer) {
        if (states.type == FacadeType.Basic) {
            FacadePhasedState facadeState = states.phasedStates[activeState];
            BlockState blockState = facadeState.stateInfo.state;
            boolean translucent = isTranslucent(blockState);
            if (translucent != (layer == ChunkSectionLayer.TRANSLUCENT)) {
                return null;
            }
            return new KeyPlugFacade(layer, side, blockState, isHollow());
        } else if (layer == ChunkSectionLayer.CUTOUT && BCModules.TRANSPORT.isLoaded()) {
            return KeyPlugBlocker.create(side);
        }
        return null;
    }

    /** Made {@code public} (was {@code private}) so {@code ModelFacadeItem}'s item-icon baking (a different
     * package) can pick the same correct {@link ChunkSectionLayer} this method already uses for in-world
     * rendering, instead of hardcoding {@link ChunkSectionLayer#TRANSLUCENT} regardless of the previewed block
     * - see that class's own porting note for the bug this caused (zero quads, hence no particle texture, for
     * any opaque preview block like the default bricks preview). */
    public static boolean isTranslucent(BlockState state) {
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, RandomSource.create(0L), parts);
        for (BlockStateModelPart part : parts) {
            if ((part.materialFlags() & BakedQuad.FLAG_TRANSLUCENT) != 0) {
                return true;
            }
        }
        return false;
    }

    @Override

    public int getBlockColor(int tintIndex) {
        FacadePhasedState state = states.phasedStates[activeState];
        BlockColors colours = Minecraft.getInstance().getBlockColors();
        BlockTintSource source = colours.getTintSource(state.stateInfo.state, tintIndex);
        if (source == null) {
            return -1;
        }
        // getBlockColor is client-only (@OnlyIn(Dist.CLIENT)) - the pipe's world is always a ClientLevel here,
        // which is the modern (client-only) BlockAndTintGetter implementation colorInWorld requires.
        ClientLevel level = (ClientLevel) holder.getPipeWorld();
        return source.colorInWorld(state.stateInfo.state, level, holder.getPipePos());
    }

    // IFacade

    @Override
    public FacadeType getType() {
        return states.getType();
    }

    @Override
    public boolean isHollow() {
        return states.isHollow();
    }

    @Override
    public IFacadePhasedState[] getPhasedStates() {
        return states.getPhasedStates();
    }
}
