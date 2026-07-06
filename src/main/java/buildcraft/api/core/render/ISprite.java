package buildcraft.api.core.render;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

/** Holds information on some sort of sprite. These might not be part of the main texture atlas (they might be from a
 * GUI texture).
 * <p>
 * <b> IMPORTANT: Unlike Minecraft's {@link TextureAtlasSprite} this uses co-ordinates between 0 and 1, rather than 0
 * and 16! </b>
 * <p>
 * <b>Porting note:</b> 1.21 has no manual "bind this texture now, then draw immediate-mode" step any more (every
 * draw call - {@code GuiGraphicsExtractor.blit(Identifier, ...)} for 2D, a {@code RenderType} for 3D - takes the
 * texture location directly), so {@link #bindTexture()} is kept only for source compatibility with older callers
 * and is a no-op everywhere; {@link #getTextureLocation()} is the real replacement, used by
 * {@code GuiGraphicsExtractor.blit(getTextureLocation(), ...)}. */
public interface ISprite {
    /** @deprecated no-op - see the class-level porting note. */
    @Deprecated
    void bindTexture();

    /** @return the resource location of the texture this sprite's U/V co-ordinates are relative to. */
    Identifier getTextureLocation();

    /** @param u A value between 0 and 1
     * @return */
    double getInterpU(double u);

    /** @param v A value between 0 and 1
     * @return */
    double getInterpV(double v);
}
