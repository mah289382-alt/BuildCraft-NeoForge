package buildcraft.lib.gui.json;

import net.minecraft.resources.Identifier;

import buildcraft.api.core.render.ISprite;

import buildcraft.lib.client.sprite.SpriteAtlas;
import buildcraft.lib.misc.SpriteUtil;

public class SpriteDelegate implements ISprite {
    public ISprite delegate;

    public SpriteDelegate(ISprite delegate) {
        this.delegate = delegate;
    }

    public SpriteDelegate() {
        this(new SpriteAtlas(SpriteUtil.missingSprite()));
    }

    @Override
    public void bindTexture() {
        // Intentionally empty - see ISprite's porting note.
    }

    @Override
    public Identifier getTextureLocation() {
        return delegate == null ? null : delegate.getTextureLocation();
    }

    @Override
    public double getInterpU(double u) {
        return delegate == null ? 0 : delegate.getInterpU(u);
    }

    @Override
    public double getInterpV(double v) {
        return delegate == null ? 0 : delegate.getInterpV(v);
    }
}
