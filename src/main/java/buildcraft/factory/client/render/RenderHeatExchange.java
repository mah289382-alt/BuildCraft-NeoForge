package buildcraft.factory.client.render;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;

import buildcraft.lib.block.BlockBCBase_Neptune;
import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.render.fluid.FluidRenderer.TankSize;
import buildcraft.lib.client.render.fluid.FluidSpriteType;
import buildcraft.lib.client.render.laser.LaserRenderer_BC8;
import buildcraft.lib.fluid.FluidSmoother;
import buildcraft.lib.fluid.FluidSmoother.FluidStackInterp;
import buildcraft.lib.misc.VecUtil;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileHeatExchange;
import buildcraft.factory.tile.TileHeatExchange.EnumProgressState;
import buildcraft.factory.tile.TileHeatExchange.ExchangeSectionEnd;
import buildcraft.factory.tile.TileHeatExchange.ExchangeSectionStart;


public class RenderHeatExchange implements BlockEntityRenderer<TileHeatExchange, RenderHeatExchange.HeatExchangeRenderState> {
    private static final Map<Direction, TankSideData> TANK_SIDES = new EnumMap<>(Direction.class);
    private static final TankSize TANK_BOTTOM, TANK_TOP;
    private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    static {
        double s = 1 / 64.0;
        TANK_BOTTOM = new TankSize(2, 0, 2, 14, 2, 14).shrink(s, 0, s);
        TANK_TOP = new TankSize(2, 14, 2, 14, 16, 14).shrink(s, 0, s);
        TankSize start = new TankSize(0, 4, 4, 2, 12, 12).shrink(0, s, s);
        TankSize end = new TankSize(14, 4, 4, 16, 12, 12).shrink(0, s, s);
        TankSideData sides = new TankSideData(start, end);
        Direction face = Direction.EAST;
        for (int i = 0; i < 4; i++) {
            TANK_SIDES.put(face, sides);
            face = face.getClockWise();
            sides = sides.rotateY();
        }
    }

    static class TankSideData {
        public final TankSize start, end;

        public TankSideData(TankSize start, TankSize end) {
            this.start = start;
            this.end = end;
        }

        public TankSideData rotateY() {
            return new TankSideData(start.rotateY(), end.rotateY());
        }
    }

    @Override
    public HeatExchangeRenderState createRenderState() {
        return new HeatExchangeRenderState();
    }

    @Override
    public void extractRenderState(
        TileHeatExchange tile, HeatExchangeRenderState state, float partialTicks, Vec3 cameraPosition,
        ModelFeatureRenderer.CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        if (!tile.isStart()) {
            state.valid = false;
            return;
        }

        ExchangeSectionStart section = (ExchangeSectionStart) tile.getSection();
        ExchangeSectionEnd sectionEnd = section.getEndSection();

        BlockState blockState = tile.getCurrentStateForBlock(BCFactoryBlocks.heatExchange.get());
        if (blockState == null) {
            state.valid = false;
            return;
        }
        state.valid = true;

        state.combinedLight = LaserRenderer_BC8.computeLightmap(
            tile.getBlockPos().getX() + 0.5, tile.getBlockPos().getY() + 0.5, tile.getBlockPos().getZ() + 0.5, 0
        );

        Direction face = blockState.getValue(BlockBCBase_Neptune.PROP_FACING).getCounterClockWise();
        state.sideTank = TANK_SIDES.get(face);
        state.face = face;

        state.bottomFluid = section.smoothedTankInput.getFluidForRender(partialTicks);
        state.bottomCapacity = section.smoothedTankInput.getCapacity();
        state.startFluid = section.smoothedTankOutput.getFluidForRender(partialTicks);
        state.startCapacity = section.smoothedTankOutput.getCapacity();

        state.middles = section.middleCount;
        state.hasEnd = sectionEnd != null;

        if (sectionEnd != null) {
            state.endDiff = sectionEnd.getTile().getBlockPos().subtract(tile.getBlockPos());
            state.topFluid = sectionEnd.smoothedTankOutput.getFluidForRender(partialTicks);
            state.topCapacity = sectionEnd.smoothedTankOutput.getCapacity();
            state.endFluid = sectionEnd.smoothedTankInput.getFluidForRender(partialTicks);
            state.endCapacity = sectionEnd.smoothedTankInput.getCapacity();

            EnumProgressState progressState = section.getProgressState();
            double progress = section.getProgress(partialTicks);
            state.progress = progress;
            state.progressState = progressState;
            if (progress > 0) {
                state.endFlowFluid = sectionEnd.smoothedTankInput.getFluidForRender();
                state.startFlowFluid = section.smoothedTankInput.getFluidForRender();
            }
        }

        state.partialTicks = partialTicks;
        state.gameTime = tile.getLevel().getGameTime();
    }

    @Override
    public void submit(
        HeatExchangeRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera
    ) {
        if (!state.valid) {
            return;
        }

        double ox = state.blockPos.getX() - camera.pos.x;
        double oy = state.blockPos.getY() - camera.pos.y;
        double oz = state.blockPos.getZ() - camera.pos.z;

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RENDER_TYPE);

        renderTank(TANK_BOTTOM, state.bottomFluid, state.bottomCapacity, state.combinedLight, ox, oy, oz, vc);
        renderTank(state.sideTank.start, state.startFluid, state.startCapacity, state.combinedLight, ox, oy, oz, vc);

        if (state.hasEnd) {
            double eox = ox + state.endDiff.getX();
            double eoy = oy + state.endDiff.getY();
            double eoz = oz + state.endDiff.getZ();
            renderTank(TANK_TOP, state.topFluid, state.topCapacity, state.combinedLight, eox, eoy, eoz, vc);
            renderTank(state.sideTank.end, state.endFluid, state.endCapacity, state.combinedLight, eox, eoy, eoz, vc);
        }

        if (state.middles > 0 && state.hasEnd && state.progress > 0) {
            Direction face = state.face;
            double length = state.middles + 2 - 4 / 16.0 - 0.02;
            double p0 = 2 / 16.0 + 0.01;
            double p1 = p0 + length - 0.01;
            double progressStart = p0;
            double progressEnd = p0 + length * state.progress;

            boolean flip = state.progressState == EnumProgressState.PREPARING;
            flip ^= face.getAxisDirection() == AxisDirection.NEGATIVE;

            if (flip) {
                progressStart = p1 - length * state.progress;
                progressEnd = p1;
            }
            BlockPos diff = BlockPos.ZERO;
            if (face.getAxisDirection() == AxisDirection.NEGATIVE) {
                diff = diff.relative(face, state.middles + 1);
            }
            double otherStart = flip ? p0 : p1 - length * state.progress;
            double otherEnd = flip ? p0 + length * state.progress : p1;
            Vec3 vDiff = new Vec3(diff).add(ox, oy, oz);
            renderFlow(
                vDiff, face, vc, progressStart + 0.01, progressEnd - 0.01, state.endFlowFluid, 4, state.partialTicks,
                state.gameTime
            );
            renderFlow(
                vDiff, face.getOpposite(), vc, otherStart, otherEnd, state.startFlowFluid, 2, state.partialTicks,
                state.gameTime
            );
        }

        bufferSource.endBatch(RENDER_TYPE);
    }

    private static void renderTank(
        TankSize size, FluidStackInterp fluid, int capacity, int combinedLight, double ox, double oy, double oz,
        VertexConsumer vc
    ) {
        if (fluid == null || fluid.amount <= 0) {
            return;
        }
        int blockLight = fluid.fluid.getFluid().getFluidType().getLightLevel(fluid.fluid) & 0xF;
        combinedLight |= blockLight << 4;
        FluidRenderer.vertex.lighti(combinedLight);
        Vec3 min = size.min().add(ox, oy, oz);
        Vec3 max = size.max().add(ox, oy, oz);
        FluidRenderer.renderFluid(FluidSpriteType.STILL, fluid.fluid, fluid.amount, capacity, min, max, vc, null);
    }

    private static void renderFlow(
        Vec3 diff, Direction face, VertexConsumer vc, double s, double e, FluidStack fluid, int point,
        float partialTicks, long gameTime
    ) {
        if (fluid == null) {
            return;
        }
        double offset = (gameTime + partialTicks) % 31 / 31.0;
        if (face.getAxisDirection() == AxisDirection.NEGATIVE) {
            offset = -offset;
            face = face.getOpposite();
        }
        Vec3 dirVec = new Vec3(face.getUnitVec3i());
        double ds = (point + 0.1) / 16.0;
        Vec3 vs = new Vec3(ds, ds, ds);
        Vec3 ve = new Vec3(1 - ds, 1 - ds, 1 - ds);
        diff = diff.subtract(VecUtil.scale(dirVec, offset));
        s += offset;
        e += offset;
        if (s < 0) {
            s++;
            e++;
            diff = diff.subtract(dirVec);
        }
        for (int i = 0; i <= e; i++) {
            Vec3 d = diff;
            diff = diff.add(dirVec);
            if (i < s - 1) {
                continue;
            }

            double s1 = s < i ? 0 : (s % 1);
            double e1 = e > i + 1 ? 1 : (e % 1);
            Vec3 localVs = VecUtil.replaceValue(vs, face.getAxis(), s1);
            Vec3 localVe = VecUtil.replaceValue(ve, face.getAxis(), e1);
            boolean[] sides = new boolean[6];
            Arrays.fill(sides, true);
            if (s < i) {
                sides[face.getOpposite().ordinal()] = false;
            }
            if (e > i + 1) {
                sides[face.ordinal()] = false;
            }
            Vec3 worldVs = localVs.add(d);
            Vec3 worldVe = localVe.add(d);
            FluidRenderer.renderFluid(FluidSpriteType.FROZEN, fluid, 1, 1, worldVs, worldVe, vc, sides);
        }
    }

    @Override
    public boolean shouldRender(TileHeatExchange tile, Vec3 cameraPosition) {
        return tile.isStart()
            && Vec3.atCenterOf(tile.getBlockPos()).closerThan(cameraPosition, getViewDistance());
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public static class HeatExchangeRenderState extends BlockEntityRenderState {
        boolean valid;
        int combinedLight;
        TankSideData sideTank;
        Direction face;

        FluidStackInterp bottomFluid, startFluid, topFluid, endFluid;
        int bottomCapacity, startCapacity, topCapacity, endCapacity;

        int middles;
        boolean hasEnd;
        BlockPos endDiff = BlockPos.ZERO;

        double progress;
        EnumProgressState progressState;
        FluidStack endFlowFluid, startFlowFluid;

        float partialTicks;
        long gameTime;
    }
}
