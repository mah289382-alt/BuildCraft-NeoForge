package buildcraft.api.transport.pipe;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;

/** <b>Porting note:</b> mirrors {@link IPipeFlowRenderer}'s class javadoc - same {@code BufferBuilder} -> {@code
 * poseStack}/{@code submitNodeCollector} redesign, same camera-relative {@code x}/{@code y}/{@code z}
 * convention. {@code @SideOnly(Side.CLIENT)} dropped - this whole interface lives under {@code
 * buildcraft.api.transport.pipe} and is only ever referenced from client-only rendering code; NeoForge has no
 * equivalent annotation for marking an interface itself client-only (that's a {@code Dist}/module-boundary
 * concern now, not a per-class marker). */
public interface IPipeBehaviourRenderer<B extends PipeBehaviour> {
    void render(B behaviour, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector);
}
