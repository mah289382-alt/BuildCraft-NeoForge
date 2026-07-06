/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/
 */

package buildcraft.transport.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.model.data.ModelProperty;

import buildcraft.api.blocks.ICustomPaintHandler;
import buildcraft.api.core.EnumPipePart;
import buildcraft.api.transport.EnumWirePart;
import buildcraft.api.transport.IItemPluggable;
import buildcraft.api.transport.WireNode;
import buildcraft.api.transport.pipe.IPipeHolder;
import buildcraft.api.transport.pipe.PipeApi;
import buildcraft.api.transport.pipe.PipeDefinition;
import buildcraft.api.transport.pluggable.PipePluggable;

import buildcraft.lib.block.BlockBCTile_Neptune;
import buildcraft.lib.misc.AdvancementUtil;
import buildcraft.lib.misc.BoundingBoxUtil;
import buildcraft.lib.misc.InventoryUtil;
import buildcraft.lib.misc.VecUtil;
import buildcraft.lib.tile.TileBC_Neptune;

import buildcraft.transport.BCTransportItems;
import buildcraft.transport.item.ItemWire;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.tile.TilePipeHolder;
import buildcraft.transport.wire.EnumWireBetween;

/** <b>Porting note:</b> the single biggest cluster in this port so far - see the per-section notes below.
 * Researched against the real decompiled/extracted NeoForge 26.1.2 + MC 1.21 sources throughout (never guessed).
 * <p>
 * <b>Model data ({@link #PROP_TILE}):</b> 1.12's {@code ExtendedBlockState}/{@code IUnlistedProperty} (passing a
 * live tile reference into the baked model by mutating the rendered {@code BlockState}) is gone entirely. The
 * modern replacement is simpler: {@code BlockEntity#getModelData()}/{@code BlockGetter#getModelData(BlockPos)}
 * let a tile hand its own live data straight to the renderer, with no BlockState mutation at all - confirmed by
 * reading the real {@code ModelData}/{@code ModelProperty} sources. {@link #PROP_TILE} is now a
 * {@code ModelProperty<TilePipeHolder>}; {@code TilePipeHolder} itself needs a matching
 * {@code getModelData()} override (added alongside its required constructor fix) returning
 * {@code ModelData.of(PROP_TILE, this)} - the actual model-baking consumer of this ({@code ModelPipe}) is a
 * separate, not-yet-pasted file with its own remaining work.
 * <p>
 * <b>Shapes/collision:</b> {@code getBoundingBox(state, source, pos)} (rendering/outline shape) and
 * {@code addCollisionBoxToList(...)} (physical collision) both collapse into the same modern hooks,
 * {@code getShape}/{@code getCollisionShape(state, level, pos, context): VoxelShape}, confirmed via
 * {@code BlockBehaviour.java}. Both now return the same combined shape (the original always collided and
 * rendered the same per-part box list), built via {@code Shapes.create(AABB)}/{@code Shapes.or(...)} from the
 * exact same box-construction logic as before, just collected into one shape instead of mutating a passed-in
 * list.
 * <p>
 * <b>Picking/raytracing ("sub-hit"):</b> 1.12's {@code RayTraceResult} had mutable {@code subHit}/{@code hitVec}/
 * {@code sideHit} fields a block's {@code collisionRayTrace} override could fill in, which then propagated all
 * the way to {@code Minecraft.objectMouseOver}. Modern {@code BlockHitResult} is an immutable record with no such
 * fields, and {@code Block#collisionRayTrace}/{@code getSelectedBoundingBox} have no hook at all any more
 * (vanilla's own block-picking is now centralised around {@code getShape}/{@code clip}, with no per-block
 * override point to inject custom per-part hit info). This means BC can no longer piggyback on vanilla's own
 * picking result for "which exact pipe part/pluggable/wire is the player aiming at" - {@link #rayTrace} is now a
 * plain (non-override) helper returning BC's own {@link PipeHitResult} wrapper (vanilla {@link BlockHitResult} +
 * a {@code subHit} index), called explicitly wherever that precision is needed (interaction, breaking, picking)
 * instead of relying on a pre-computed vanilla result. The one direct casualty: the "highlight outline matches
 * exactly the sub-part you're aiming at" visual nicety has no replacement hook and is dropped - the block now
 * highlights with its single combined {@code getShape()} outline instead, a minor, accepted cosmetic
 * simplification (same category as other accepted cosmetic losses elsewhere in this port).
 * {@code AABB#calculateIntercept} -&gt; {@code AABB#clip(Vec3, Vec3): Optional<Vec3>}.
 * <p>
 * <b>Interaction/breaking:</b> {@code onBlockActivated} -&gt; split across the modern {@code useItemOn}/
 * {@code useWithoutItem} hooks (both delegate to a shared {@link #activate} helper, since the original handled
 * both held-item and empty-hand cases in one method). {@code removedByPlayer} (compute+drop custom items,
 * called before the block is actually removed) -&gt; {@code playerWillDestroy(level, pos, state, player):
 * BlockState} - confirmed via {@code Block.java} this fires at the exact same point in the same role.
 * {@code harvestBlock} (stat/exhaustion, called after) -&gt; {@code playerDestroy(...)}, calling the same
 * {@code player.awardStat}/{@code causeFoodExhaustion} vanilla itself uses, deliberately *not* calling
 * {@code super}/{@code dropResources} since custom items were already dropped in {@code playerWillDestroy}.
 * {@code getDrops(NonNullList, BlockGetter, BlockPos, BlockState, int)} (manual list, used for non-player
 * removal e.g. explosions) -&gt; {@code getDrops(BlockState, LootParams.Builder): List<ItemStack>} - the tile is
 * recovered via {@code LootContextParams.BLOCK_ENTITY} instead of a passed-in {@code BlockPos}.
 * {@code getPickBlock} -&gt; the NeoForge "player-sensitive" {@code IBlockExtension#getCloneItemStack(LevelReader,
 * BlockPos, BlockState, boolean, Player)}, recomputing the precise sub-hit via {@link #rayTrace} from the
 * player directly (no {@code HitResult} param exists on this hook any more, confirmed via the real
 * decompiled {@code IBlockExtension.java}). {@code onEntityCollidedWithBlock} -&gt; {@code entityInside(state,
 * level, pos, entity, effectApplier, isPrecise)}, confirmed real on {@code BlockBehaviour.java}.
 * {@code Entity#getPositionVector} -&gt; {@code position()}. {@code Player#getHeldItem(hand)} -&gt;
 * {@code getItemInHand(hand)}. {@code player.capabilities.isCreativeMode} -&gt; {@code player.isCreative()}.
 * {@code DyeColor#getMetadata()}/{@code byMetadata(int)} -&gt; {@code getId()}/{@code byId(int)}.
 * {@code WireNode#relative(Direction)} was a pre-existing bug (no such method ever existed on {@code WireNode},
 * confirmed by reading it directly) - the real method is {@code offset(Direction)}, fixed here as a genuine bug
 * fix, not just a port.
 * <p>
 * <b>Item-with-colour construction:</b> the 3-arg {@code ItemStack(Item, count, meta)} constructor is gone -
 * {@code ItemWire} itself was still on the old metadata-variant system (same shape as the already-ported
 * {@code ItemRedstoneChipset}/{@code ItemPluggableLens}), so it was given the same NBT-backed
 * {@code getStack(DyeColor, int)}/{@code getColour(ItemStack)} treatment as part of this fix, and every wire
 * stack construction here now goes through that instead of a raw {@code new ItemStack(item, count, meta)}.
 * {@code BCTransportItems.wire}/{@code pipeItemDiamond}/{@code plugBlocker} themselves remain plain
 * (not-yet-{@code DeferredItem}) fields, referenced unchanged - that conversion is a separate, larger,
 * already-flagged cluster (the ~49 {@code ItemPipeHolder} fields), not expanded into here.
 * <p>
 * <b>Redstone/explosion/face-shape:</b> {@code canConnectRedstone}/{@code canProvidePower}/{@code
 * getStrongPower}/{@code getWeakPower} -&gt; confirmed {@code canConnectRedstone}/{@code canProvidePower} are
 * unchanged (still real {@code IBlockExtension}/{@code BlockBehaviour} hooks); {@code getStrongPower}/{@code
 * getWeakPower} -&gt; {@code getDirectSignal}/{@code getSignal} (renamed, same role). {@code
 * getExplosionResistance(Level, BlockPos, Entity, Explosion)} -&gt; the NeoForge "location sensitive" overload
 * {@code getExplosionResistance(BlockState, BlockGetter, BlockPos, Explosion)} (same pattern already used for
 * {@code PluggableFacade}), reading the source entity via {@code Explosion#getDirectSourceEntity()} instead of a
 * separate parameter. {@code BlockFaceShape}/{@code getBlockFaceShape}/{@code isSideSolid} (1.12's per-face
 * solidity classification) have no override hook at all any more - modern {@code isFaceSturdy} is purely
 * *derived* from the block's own {@code VoxelShape}, confirmed via {@code BlockBehaviour.BlockStateBase}, not an
 * overridable per-block method - so a solid pluggable's own {@code getBoundingBox()} contributing to the
 * combined shape is the only lever left, and is already covered by the shape-building above; the separate
 * {@code isSideSolid}/{@code getBlockFaceShape} overrides and {@code canBeConnectedTo} (confirmed via grep to
 * have zero real callers anywhere - it was a Forge hook that no longer exists, not actually wired to anything)
 * are dropped, kept only as plain (non-override) helpers where {@code PipePluggable} still exposes the
 * underlying query.
 * <p>
 * <b>Particle effects (dropped, not ported):</b> {@code addHitEffects}/{@code addDestroyEffects} (1.12,
 * still real hooks but confirmed via the real {@code IClientBlockExtensions.java} to now live on a *separate*
 * client-extension-registration interface, not a direct {@code Block} override at all any more) and {@code
 * addLandingEffects}/{@code addRunningEffects}'s actual particle-spawning implementations (which built
 * {@code ParticleDigging}/{@code ParticleBlockDust} - 1.12 particle classes that don't exist in any form in this
 * MC version) are dropped entirely, along with their {@code getHitSpriteInfo}/{@code HitSpriteInfo}/{@code
 * spawnLandingParticles}/{@code spawnRunningParticles} support code. This is a deliberate, accepted cosmetic
 * simplification (vanilla's own generic block-break/landing/running particles show instead, using the block's
 * default texture) rather than chasing a second new registration subsystem on top of everything else in this
 * file - flagged here rather than silently dropped. */
public class BlockPipeHolder extends BlockBCTile_Neptune implements ICustomPaintHandler {
    /** See this class's "Model data" porting note. */
    public static final ModelProperty<TilePipeHolder> PROP_TILE = new ModelProperty<>();

    // One boolean property per face, mirroring FenceBlock's approach: vanilla propagates these via
    // updateShape() on both sides simultaneously, so the client chunk re-renders in the same tick
    // the block is placed — no server round-trip required for the visual update.
    public static final BooleanProperty CONNECTED_DOWN  = BooleanProperty.create("connected_down");
    public static final BooleanProperty CONNECTED_UP    = BooleanProperty.create("connected_up");
    public static final BooleanProperty CONNECTED_NORTH = BooleanProperty.create("connected_north");
    public static final BooleanProperty CONNECTED_SOUTH = BooleanProperty.create("connected_south");
    public static final BooleanProperty CONNECTED_WEST  = BooleanProperty.create("connected_west");
    public static final BooleanProperty CONNECTED_EAST  = BooleanProperty.create("connected_east");
    public static final Map<Direction, BooleanProperty> CONNECTED_BY_DIR;
    static {
        Map<Direction, BooleanProperty> m = new EnumMap<>(Direction.class);
        m.put(Direction.DOWN,  CONNECTED_DOWN);
        m.put(Direction.UP,    CONNECTED_UP);
        m.put(Direction.NORTH, CONNECTED_NORTH);
        m.put(Direction.SOUTH, CONNECTED_SOUTH);
        m.put(Direction.WEST,  CONNECTED_WEST);
        m.put(Direction.EAST,  CONNECTED_EAST);
        CONNECTED_BY_DIR = m;
    }

    private static final AABB BOX_CENTER = new AABB(0.25, 0.25, 0.25, 0.75, 0.75, 0.75);
    private static final AABB BOX_DOWN = new AABB(0.25, 0, 0.25, 0.75, 0.25, 0.75);
    private static final AABB BOX_UP = new AABB(0.25, 0.75, 0.25, 0.75, 1, 0.75);
    private static final AABB BOX_NORTH = new AABB(0.25, 0.25, 0, 0.75, 0.75, 0.25);
    private static final AABB BOX_SOUTH = new AABB(0.25, 0.25, 0.75, 0.75, 0.75, 1);
    private static final AABB BOX_WEST = new AABB(0, 0.25, 0.25, 0.25, 0.75, 0.75);
    private static final AABB BOX_EAST = new AABB(0.75, 0.25, 0.25, 1, 0.75, 0.75);
    private static final AABB[] BOX_FACES = { BOX_DOWN, BOX_UP, BOX_NORTH, BOX_SOUTH, BOX_WEST, BOX_EAST };

    private static final Identifier ADVANCEMENT_LOGIC_TRANSPORTATION
        = Identifier.parse("buildcrafttransport:logic_transportation");

    public BlockPipeHolder(BlockBehaviour.Properties properties, String id) {
        super(properties.noOcclusion(), id);
        registerDefaultState(stateDefinition.any()
            .setValue(CONNECTED_DOWN,  false)
            .setValue(CONNECTED_UP,    false)
            .setValue(CONNECTED_NORTH, false)
            .setValue(CONNECTED_SOUTH, false)
            .setValue(CONNECTED_WEST,  false)
            .setValue(CONNECTED_EAST,  false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(CONNECTED_DOWN, CONNECTED_UP, CONNECTED_NORTH, CONNECTED_SOUTH, CONNECTED_WEST, CONNECTED_EAST);
    }

    /** Simple neighbour check: is the adjacent block another pipe? Used by updateShape for instant
     *  client-side visual — the server's authoritative connection logic (colour, behaviour, pluggables)
     *  runs separately and syncs back via ClientboundBlockEntityDataPacket. */
    private static boolean isPipeNeighbour(BlockGetter level, BlockPos neighbourPos) {
        return level.getBlockEntity(neighbourPos) instanceof TilePipeHolder;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState();
        for (Direction face : Direction.values()) {
            state = state.setValue(CONNECTED_BY_DIR.get(face), isPipeNeighbour(level, pos.relative(face)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.setValue(CONNECTED_BY_DIR.get(dir), isPipeNeighbour(level, neighbourPos));
    }

    // basics

    @Override
    public TileBC_Neptune createTileEntity(BlockPos pos, BlockState state) {
        return new TilePipeHolder(pos, state);
    }

    // Shapes (collision + rendering outline - see class javadoc)

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return computeShape(level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return computeShape(level, pos);
    }

    private static VoxelShape computeShape(BlockGetter access, BlockPos pos) {
        TilePipeHolder tile = getPipe(access, pos, false);
        if (tile == null) {
            return Shapes.block();
        }
        List<VoxelShape> shapes = new ArrayList<>();
        Pipe pipe = tile.getPipe();
        if (pipe != null) {
            shapes.add(Shapes.create(BOX_CENTER));
            for (Direction face : Direction.values()) {
                float conSize = pipe.getConnectedDist(face);
                if (conSize > 0) {
                    AABB aabb = BOX_FACES[face.ordinal()];
                    if (conSize != 0.25f) {
                        Vec3 center = VecUtil.offset(new Vec3(0.5, 0.5, 0.5), face, 0.25 + (conSize / 2));
                        Vec3 radius = new Vec3(0.25, 0.25, 0.25);
                        radius = VecUtil.replaceValue(radius, face.getAxis(), conSize / 2);
                        Vec3 min = center.subtract(radius);
                        Vec3 max = center.add(radius);
                        aabb = BoundingBoxUtil.makeFrom(min, max);
                    }
                    shapes.add(Shapes.create(aabb));
                }
            }
        }
        for (Direction face : Direction.values()) {
            PipePluggable pluggable = tile.getPluggable(face);
            if (pluggable != null) {
                shapes.add(Shapes.create(pluggable.getBoundingBox()));
            }
        }
        for (EnumWirePart part : tile.getWireManager().parts.keySet()) {
            shapes.add(Shapes.create(part.boundingBox));
        }
        for (EnumWireBetween between : tile.getWireManager().betweens.keySet()) {
            shapes.add(Shapes.create(between.boundingBox));
        }
        if (shapes.isEmpty()) {
            return Shapes.block();
        }
        VoxelShape result = shapes.get(0);
        for (int i = 1; i < shapes.size(); i++) {
            result = Shapes.or(result, shapes.get(i));
        }
        return result;
    }

    // Picking / raytracing (see class javadoc)

    /** Wraps a vanilla {@link BlockHitResult} with the same "which exact pipe part" index 1.12's mutable
     * {@code RayTraceResult.subHit} field used to carry. */
    public static final class PipeHitResult {
        public final BlockHitResult vanilla;
        public final int subHit;

        PipeHitResult(BlockHitResult vanilla, int subHit) {
            this.vanilla = vanilla;
            this.subHit = subHit;
        }

        public Vec3 getLocation() {
            return vanilla.getLocation();
        }

        public Direction getDirection() {
            return vanilla.getDirection();
        }
    }

    @Nullable
    public static PipeHitResult rayTrace(Level world, BlockPos pos, Player player) {
        Vec3 start = player.position().add(0, player.getEyeHeight(), 0);
        Vec3 end = start.add(player.getLookAngle().normalize().scale(player.blockInteractionRange()));
        return rayTrace(world, pos, start, end);
    }

    @Nullable
    public static PipeHitResult rayTrace(Level world, BlockPos pos, Vec3 start, Vec3 end) {
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile == null) {
            return computeTrace(null, pos, start, end, Shapes.block().bounds(), 400);
        }
        PipeHitResult best = null;
        Pipe pipe = tile.getPipe();
        boolean computed = false;
        if (pipe != null) {
            computed = true;
            best = computeTrace(best, pos, start, end, BOX_CENTER, 0);
            for (Direction face : Direction.values()) {
                float conSize = pipe.getConnectedDist(face);
                if (conSize > 0) {
                    AABB aabb = BOX_FACES[face.ordinal()];
                    if (conSize != 0.25f) {
                        Vec3 center = VecUtil.offset(new Vec3(0.5, 0.5, 0.5), face, 0.25 + (conSize / 2));
                        Vec3 radius = new Vec3(0.25, 0.25, 0.25);
                        radius = VecUtil.replaceValue(radius, face.getAxis(), conSize / 2);
                        Vec3 min = center.subtract(radius);
                        Vec3 max = center.add(radius);
                        aabb = BoundingBoxUtil.makeFrom(min, max);
                    }
                    best = computeTrace(best, pos, start, end, aabb, face.ordinal() + 1);
                }
            }
        }
        for (Direction face : Direction.values()) {
            PipePluggable pluggable = tile.getPluggable(face);
            if (pluggable != null) {
                AABB bb = pluggable.getBoundingBox();
                best = computeTrace(best, pos, start, end, bb, face.ordinal() + 1 + 6);
                computed = true;
            }
        }
        for (EnumWirePart part : tile.getWireManager().parts.keySet()) {
            best = computeTrace(best, pos, start, end, part.boundingBox, part.ordinal() + 1 + 6 + 6);
            computed = true;
        }
        for (EnumWireBetween between : tile.getWireManager().betweens.keySet()) {
            best = computeTrace(best, pos, start, end, between.boundingBox, between.ordinal() + 1 + 6 + 6 + 8);
            computed = true;
        }
        if (!computed) {
            return computeTrace(null, pos, start, end, Shapes.block().bounds(), 400);
        }
        return best;
    }

    @Nullable
    public static EnumWirePart rayTraceWire(BlockPos pos, Vec3 start, Vec3 end) {
        Vec3 realStart = start.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 realEnd = end.subtract(pos.getX(), pos.getY(), pos.getZ());
        EnumWirePart best = null;
        double dist = 1000;
        for (EnumWirePart part : EnumWirePart.VALUES) {
            Vec3 hit = part.boundingBoxPossible.clip(realStart, realEnd).orElse(null);
            if (hit != null) {
                double nextDist = hit.distanceToSqr(realStart);
                if (best == null || dist > nextDist) {
                    best = part;
                    dist = nextDist;
                }
            }
        }
        return best;
    }

    @Nullable
    private static PipeHitResult computeTrace(
        PipeHitResult lastBest, BlockPos pos, Vec3 start, Vec3 end, AABB aabb, int part
    ) {
        Vec3 startRel = start.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 endRel = end.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 hitRel = aabb.clip(startRel, endRel).orElse(null);
        if (hitRel == null) {
            return lastBest;
        }
        Vec3 hit = hitRel.add(pos.getX(), pos.getY(), pos.getZ());
        Direction side = Direction.getApproximateNearest(hitRel.x - aabb.getCenter().x, hitRel.y - aabb.getCenter().y,
            hitRel.z - aabb.getCenter().z);
        BlockHitResult vanilla = new BlockHitResult(hit, side, pos, false);
        PipeHitResult next = new PipeHitResult(vanilla, part);
        if (lastBest == null) {
            return next;
        }
        double distLast = lastBest.getLocation().distanceToSqr(start);
        double distNext = hit.distanceToSqr(start);
        return distLast > distNext ? next : lastBest;
    }

    @Nullable
    public static Direction getPartSideHit(PipeHitResult trace) {
        if (trace.subHit <= 0) {
            return trace.getDirection();
        }
        if (trace.subHit <= 6) {
            return Direction.values()[trace.subHit - 1];
        }
        if (trace.subHit <= 6 + 6) {
            return Direction.values()[trace.subHit - 1 - 6];
        }
        return null;
    }

    @Nullable
    public static EnumWirePart getWirePartHit(PipeHitResult trace) {
        if (trace.subHit <= 6 + 6) {
            return null;
        } else if (trace.subHit <= 6 + 6 + 8) {
            return EnumWirePart.VALUES[trace.subHit - 1 - 6 - 6];
        } else {
            return null;
        }
    }

    @Nullable
    public static EnumWireBetween getWireBetweenHit(PipeHitResult trace) {
        if (trace.subHit <= 6 + 6 + 8) {
            return null;
        } else if (trace.subHit <= 6 + 6 + 8 + EnumWireBetween.VALUES.length) {
            return EnumWireBetween.VALUES[trace.subHit - 1 - 6 - 6 - 8];
        } else {
            return null;
        }
    }

    // Interaction (see class javadoc)

    @Override
    protected InteractionResult useItemOn(
        ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand,
        BlockHitResult hitResult
    ) {
        return activate(world, pos, player, hand) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hitResult) {
        return activate(world, pos, player, InteractionHand.MAIN_HAND)
            ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private boolean activate(Level world, BlockPos pos, Player player, InteractionHand hand) {
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile == null) {
            return false;
        }
        PipeHitResult trace = rayTrace(world, pos, player);
        if (trace == null) {
            return false;
        }
        Direction realSide = getPartSideHit(trace);
        if (realSide == null) {
            realSide = trace.getDirection();
        }
        float hitX = (float) (trace.getLocation().x - pos.getX());
        float hitY = (float) (trace.getLocation().y - pos.getY());
        float hitZ = (float) (trace.getLocation().z - pos.getZ());
        if (trace.subHit > 6 && trace.subHit <= 12) {
            PipePluggable existing = tile.getPluggable(realSide);
            if (existing != null) {
                return existing.onPluggableActivate(player, trace.vanilla, hitX, hitY, hitZ);
            }
        }

        EnumPipePart part = trace.subHit == 0 ? EnumPipePart.CENTER : EnumPipePart.fromFacing(realSide);

        ItemStack held = player.getItemInHand(hand);
        Item item = held.isEmpty() ? null : held.getItem();
        PipePluggable existing = tile.getPluggable(realSide);
        if (item instanceof IItemPluggable itemPlug && existing == null) {
            PipePluggable plug = itemPlug.onPlace(held, tile, realSide, player, hand);
            if (plug == null) {
                return false;
            } else {
                tile.replacePluggable(realSide, plug);
                plug.onPlacedBy(player);
                if (!player.isCreative()) {
                    held.shrink(1);
                }
                return true;
            }
        }
        if (item instanceof ItemWire) {
            EnumWirePart wirePartHit = getWirePartHit(trace);
            EnumWirePart wirePart;
            TilePipeHolder attachTile = tile;
            if (wirePartHit != null) {
                WireNode node = new WireNode(pos, wirePartHit);
                node = node.offset(trace.getDirection());
                wirePart = node.part;
                if (!node.pos.equals(pos)) {
                    attachTile = getPipe(world, node.pos, false);
                }
            } else {
                Vec3 hitVec = trace.getLocation();
                wirePart = EnumWirePart.get(
                    (hitVec.x % 1 + 1) % 1 > 0.5, (hitVec.y % 1 + 1) % 1 > 0.5,
                    (hitVec.z % 1 + 1) % 1 > 0.5
                );
            }
            if (wirePart != null && attachTile != null) {
                DyeColor colour = ItemWire.getColour(held);
                boolean attached = attachTile.getWireManager().addPart(wirePart, colour);
                attachTile.scheduleNetworkUpdate(IPipeHolder.PipeMessageReceiver.WIRES);
                if (attached) {
                    WireNode from = new WireNode(attachTile.getPipePos(), wirePart);

                    boolean isNowConnected = false;
                    for (Direction dir : Direction.values()) {
                        WireNode to = from.offset(dir);
                        if (to.pos.equals(attachTile.getPipePos())) {
                            if (attachTile.getWireManager().getColorOfPart(to.part) == colour) {
                                isNowConnected = true;
                                break;
                            }
                        } else {
                            BlockEntity localTile = attachTile.getLocalTile(to.pos);
                            if (localTile instanceof TilePipeHolder localPipeHolder) {
                                if (localPipeHolder.getWireManager().getColorOfPart(to.part) == colour) {
                                    isNowConnected = true;
                                    break;
                                }
                            }
                        }
                    }
                    if (isNowConnected) {
                        AdvancementUtil.unlockAdvancement(player, ADVANCEMENT_LOGIC_TRANSPORTATION);
                    }

                    if (!player.isCreative()) {
                        held.shrink(1);
                    }
                }
                if (attached) {
                    return true;
                }
            }
        }
        Pipe pipe = tile.getPipe();
        if (pipe == null) {
            return false;
        }
        if (pipe.behaviour.onPipeActivate(player, trace.vanilla, hitX, hitY, hitZ, part)) {
            return true;
        }
        if (pipe.flow.onFlowActivate(player, trace.vanilla, hitX, hitY, hitZ, part)) {
            return true;
        }
        return false;
    }

    @Override
    public BlockState playerWillDestroy(Level world, BlockPos pos, BlockState state, Player player) {
        if (!world.isClientSide()) {
            TilePipeHolder tile = getPipe(world, pos, false);
            if (tile != null) {
                NonNullList<ItemStack> toDrop = NonNullList.create();
                PipeHitResult trace = rayTrace(world, pos, player);
                Direction side = null;
                EnumWirePart part = null;
                EnumWireBetween between = null;

                if (trace != null && trace.subHit > 6) {
                    side = getPartSideHit(trace);
                    part = getWirePartHit(trace);
                    between = getWireBetweenHit(trace);
                }

                if (side != null) {
                    removePluggable(side, tile, toDrop);
                    if (!player.isCreative()) {
                        InventoryUtil.dropAll(world, pos, toDrop);
                    }
                    return state;
                } else if (part != null) {
                    toDrop.add(BCTransportItems.wire.getStack(tile.wireManager.getColorOfPart(part), 1));
                    tile.wireManager.removePart(part);
                    if (!player.isCreative()) {
                        InventoryUtil.dropAll(world, pos, toDrop);
                    }
                    tile.scheduleNetworkUpdate(IPipeHolder.PipeMessageReceiver.WIRES);
                    return state;
                } else if (between != null) {
                    int count = between.to == null ? 2 : 1;
                    toDrop.add(BCTransportItems.wire.getStack(tile.wireManager.getColorOfPart(between.parts[0]), count));
                    if (between.to == null) {
                        tile.wireManager.removeParts(Arrays.asList(between.parts));
                    } else {
                        tile.wireManager.removePart(between.parts[0]);
                    }
                    if (!player.isCreative()) {
                        InventoryUtil.dropAll(world, pos, toDrop);
                    }
                    tile.scheduleNetworkUpdate(IPipeHolder.PipeMessageReceiver.WIRES);
                    return state;
                } else {
                    toDrop.addAll(computeDrops(tile));
                    for (Direction face : Direction.values()) {
                        removePluggable(face, tile, NonNullList.create());
                    }
                    if (!player.isCreative()) {
                        InventoryUtil.dropAll(world, pos, toDrop);
                    }
                }
            }
        }
        return super.playerWillDestroy(world, pos, state, player);
    }

    @Override
    public void playerDestroy(
        Level world, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity,
        ItemStack destroyedWith
    ) {
        // Custom drops were already computed/dropped in playerWillDestroy - just the stat/exhaustion side
        // effects remain (deliberately not calling super/dropResources, which would add a loot-table drop).
        player.awardStat(Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(0.005F);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity te = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (te instanceof TilePipeHolder tile) {
            return computeDrops(tile);
        }
        return super.getDrops(state, params);
    }

    private static NonNullList<ItemStack> computeDrops(TilePipeHolder tile) {
        NonNullList<ItemStack> toDrop = NonNullList.create();
        for (Direction face : Direction.values()) {
            PipePluggable pluggable = tile.getPluggable(face);
            if (pluggable != null) {
                pluggable.addDrops(toDrop, 0);
            }
        }
        for (DyeColor color : tile.wireManager.parts.values()) {
            toDrop.add(BCTransportItems.wire.getStack(color, 1));
        }
        Pipe pipe = tile.getPipe();
        if (pipe != null) {
            pipe.addDrops(toDrop, 0);
        }
        return toDrop;
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        Entity exploder = explosion.getDirectSourceEntity();
        if (exploder != null) {
            Vec3 subtract = exploder.position().subtract(new Vec3(pos.getX(), pos.getY(), pos.getZ()).add(VecUtil.VEC_HALF)).normalize();
            Direction side = Arrays.stream(Direction.values())
                .min(Comparator.comparing(facing -> new Vec3(facing.getUnitVec3i()).distanceTo(subtract)))
                .orElseThrow(IllegalArgumentException::new);
            TilePipeHolder tile = getPipe(level, pos, false);
            if (tile != null) {
                PipePluggable pluggable = tile.getPluggable(side);
                if (pluggable != null) {
                    float explosionResistance = pluggable.getExplosionResistance(exploder, explosion);
                    if (explosionResistance > 0) {
                        return explosionResistance;
                    }
                }
            }
        }
        return super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    protected void entityInside(
        BlockState state, Level world, BlockPos pos, Entity entity,
        InsideBlockEffectApplier effectApplier, boolean isPrecise
    ) {
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile == null) {
            return;
        }
        Pipe pipe = tile.getPipe();
        if (pipe != null) {
            pipe.getBehaviour().onEntityCollide(entity);
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader world, BlockPos pos, BlockState state, boolean includeData, @Nullable Player player) {
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile == null || player == null || !(world instanceof Level level)) {
            return ItemStack.EMPTY;
        }
        PipeHitResult target = rayTrace(level, pos, player);
        if (target == null) {
            return ItemStack.EMPTY;
        }
        if (target.subHit <= 6) {
            Pipe pipe = tile.getPipe();
            if (pipe != null) {
                PipeDefinition def = pipe.getDefinition();
                Item item = (Item) PipeApi.pipeRegistry.getItemForPipe(def);
                if (item != null) {
                    return new ItemStack(item, 1);
                }
            }
        } else if (target.subHit <= 12) {
            int pluggableHit = target.subHit - 7;
            Direction face = Direction.values()[pluggableHit];
            PipePluggable plug = tile.getPluggable(face);
            if (plug != null) {
                return plug.getPickStack();
            }
        } else {
            EnumWirePart part = null;
            EnumWireBetween between = null;

            part = getWirePartHit(target);
            between = getWireBetweenHit(target);

            if (part != null && tile.wireManager.getColorOfPart(part) != null) {
                return BCTransportItems.wire.getStack(tile.wireManager.getColorOfPart(part), 1);
            } else if (between != null && tile.wireManager.getColorOfPart(between.parts[0]) != null) {
                return BCTransportItems.wire.getStack(tile.wireManager.getColorOfPart(between.parts[0]), 1);
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean canBeConnectedTo(BlockGetter world, BlockPos pos, Direction facing) {
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile == null) {
            return false;
        }
        PipePluggable pluggable = tile.getPluggable(facing);
        return pluggable != null && pluggable.canBeConnected();
    }

    private static void removePluggable(Direction side, TilePipeHolder tile, NonNullList<ItemStack> toDrop) {
        PipePluggable removed = tile.replacePluggable(side, null);
        if (removed != null) {
            removed.onRemove();
            removed.addDrops(toDrop, 0);
        }
    }

    public static TilePipeHolder getPipe(BlockGetter access, BlockPos pos, boolean requireServer) {
        if (access instanceof Level level) {
            return getPipe(level, pos, requireServer);
        }
        if (requireServer) {
            return null;
        }
        BlockEntity tile = access.getBlockEntity(pos);
        if (tile instanceof TilePipeHolder pipeHolder) {
            return pipeHolder;
        }
        return null;
    }

    public static TilePipeHolder getPipe(Level world, BlockPos pos, boolean requireServer) {
        if (requireServer && world.isClientSide()) {
            return null;
        }
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TilePipeHolder pipeHolder) {
            return pipeHolder;
        }
        return null;
    }

    // Block overrides

    @Override

    public boolean addLandingEffects(
        BlockState state, ServerLevel world, BlockPos pos, BlockState iblockstate, LivingEntity entity,
        int numberOfParticles
    ) {
        // Custom landing-particle sprite selection dropped - see class javadoc ("Particle effects" section).
        return false;
    }

    @Override

    public boolean addRunningEffects(BlockState state, Level world, BlockPos pos, Entity entity) {
        // Custom running-particle sprite selection dropped - see class javadoc ("Particle effects" section).
        return false;
    }

    // paint

    @Override
    public InteractionResult attemptPaint(
        Level world, BlockPos pos, BlockState state, Vec3 hitPos, Direction hitSide, DyeColor paintColour
    ) {
        TilePipeHolder tile = getPipe(world, pos, true);
        if (tile == null) {
            return InteractionResult.PASS;
        }

        Pipe pipe = tile.getPipe();
        if (pipe == null) {
            return InteractionResult.FAIL;
        }
        if (pipe.getColour() == paintColour || !pipe.definition.canBeColoured) {
            return InteractionResult.FAIL;
        } else {
            pipe.setColour(paintColour);
            return InteractionResult.SUCCESS;
        }
    }

    // rendering / redstone

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter world, BlockPos pos, @Nullable Direction side) {
        if (side == null) return false;
        TilePipeHolder tile = getPipe(world, pos, false);
        if (tile != null) {
            PipePluggable pluggable = tile.getPluggable(side.getOpposite());
            return pluggable != null && pluggable.canConnectToRedstone(side);
        }
        return false;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getDirectSignal(BlockState blockState, BlockGetter blockAccess, BlockPos pos, Direction side) {
        if (side == null) {
            return 0;
        }
        TilePipeHolder tile = getPipe(blockAccess, pos, false);
        if (tile != null) {
            return tile.getRedstoneOutput(side.getOpposite());
        }
        return 0;
    }

    @Override
    protected int getSignal(BlockState blockState, BlockGetter blockAccess, BlockPos pos, Direction side) {
        return getDirectSignal(blockState, blockAccess, pos, side);
    }
}
