package buildcraft.api.transport.pluggable;

import java.util.List;

import net.minecraft.client.resources.model.geometry.BakedQuad;


/** <b>Porting note:</b> {@code net.minecraft.client.renderer.block.model.BakedQuad} ->
 * {@code net.minecraft.client.resources.model.geometry.BakedQuad}. */

public interface IPluggableStaticBaker<K extends PluggableModelKey> {
    List<BakedQuad> bake(K key);
}
