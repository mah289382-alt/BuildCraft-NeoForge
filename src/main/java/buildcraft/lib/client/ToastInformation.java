package buildcraft.lib.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import buildcraft.lib.gui.ISimpleDrawable;
import buildcraft.lib.misc.LocaleUtil;

public class ToastInformation implements Toast {
    // Porting note: reuses vanilla's own toast background sprite (SystemToast does the same), rather than
    // shipping a duplicate BuildCraft-specific texture for what's just a plain rounded toast frame.
    private static final Identifier BACKGROUND_SPRITE = Identifier.withDefaultNamespace("toast/system");

    public final String localeKey;
    public final ISimpleDrawable icon;
    private final Object type;
    private boolean wantsHide = false;

    public ToastInformation(String localeKey, ISimpleDrawable icon, Object type) {
        this.localeKey = localeKey;
        this.icon = icon;
        this.type = type;
    }

    public ToastInformation(String localeKey, ISimpleDrawable icon) {
        this(localeKey, icon, NO_TOKEN);
    }

    @Override
    public Visibility getWantedVisibility() {
        return wantsHide ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs) {
        if (fullyVisibleForMs >= 5000L) {
            wantsHide = true;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND_SPRITE, 0, 0, width(), height());
        int x = 10;
        if (icon != null) {
            icon.drawAt(graphics, 10, 8);
            x = 30;
        }
        graphics.text(font, LocaleUtil.localize(localeKey), x, 13, -1);
    }

    @Override
    public Object getToken() {
        return type;
    }
}
