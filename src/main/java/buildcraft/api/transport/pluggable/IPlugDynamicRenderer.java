package buildcraft.api.transport.pluggable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;

/** <b>Porting note:</b> mirrors {@link buildcraft.api.transport.pipe.IPipeFlowRenderer}'s class javadoc - same
 * {@code BufferBuilder} -> {@code poseStack}/{@code submitNodeCollector} redesign, same camera-relative
 * {@code x}/{@code y}/{@code z} convention. */
public interface IPlugDynamicRenderer<P extends PipePluggable> {
    void render(P plug, double x, double y, double z, float partialTicks, PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector);
}
