package buildcraft.api.transport.pipe;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** <b>Porting note:</b> {@code BufferBuilder} (a single, globally-bound immediate-mode vertex buffer) is gone -
 * the parameters here now mirror {@code BlockEntityRenderer#submit}'s own shape exactly (confirmed against the
 * already-ported {@code RenderLaser}/{@code RenderMiningWell}/{@code RenderZonePlanner}, all called from {@code
 * RenderPipeHolder}'s own {@code submit}), since different flow contents need genuinely different modern
 * primitives: most (fluids/power/RF - raw quad geometry) pull their own {@code VertexConsumer} from {@code
 * Minecraft.getInstance().renderBuffers().bufferSource()} for whichever {@link MultiBufferSource.BufferSource}-
 * scoped {@code RenderType} they need (matching {@code RenderLaser}'s pattern, which similarly ignores its own
 * {@code submitNodeCollector} param for raw-quad drawing) - but item-stack content ({@code
 * PipeFlowRendererItems}, via {@code ItemRenderUtil#renderItemStack}) genuinely needs the real {@code
 * poseStack}/{@code submitNodeCollector} passed down from the current frame's render graph, not a freshly
 * fetched global buffer source. Passing both lets each implementer pick whichever it actually needs.
 * {@code x}/{@code y}/{@code z} are camera-relative (matching the established {@code ox = pos - camera.pos}
 * pattern), not tile-relative-via-the-removed {@code BufferBuilder#setTranslation}. Lighting is no longer
 * pushed via a single {@code FluidRenderer.vertex.lighti(combinedLight)} call wrapping the whole draw from
 * outside - implementers compute and set it themselves (still via that same field, just locally). */
public interface IPipeFlowRenderer<F extends PipeFlow> {
    /** @param flow The flow to render
     * @param x The render position's X coordinate, relative to the current camera.
     * @param y The render position's Y coordinate, relative to the current camera.
     * @param z The render position's Z coordinate, relative to the current camera.
     * @param partialTicks
     * @param poseStack The current frame's pose stack, as supplied to {@code BlockEntityRenderer#submit} - needed
     *         only by implementers that submit through {@code ItemStackRenderState}/{@code SubmitNodeCollector}.
     * @param submitNodeCollector The current frame's submit-node collector, as supplied to {@code
     *         BlockEntityRenderer#submit} - same caveat as {@code poseStack}. */
    void render(F flow, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector);
}
