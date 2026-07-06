package buildcraft.api.transport.pipe;

import java.util.List;

import net.minecraft.client.resources.model.geometry.BakedQuad;

/** <b>Porting note:</b> {@code net.minecraft.client.renderer.block.model.BakedQuad} ->
 * {@code net.minecraft.client.resources.model.geometry.BakedQuad}. */
public interface IPipeFlowBaker<F extends PipeFlow> {
    List<BakedQuad> bake(F flow);
}
