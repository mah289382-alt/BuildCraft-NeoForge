package buildcraft.lib.gui.button;

import com.mojang.blaze3d.opengl.GlStateManager;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import buildcraft.lib.gui.BuildCraftGui;
import buildcraft.lib.gui.ISimpleDrawable;
import buildcraft.lib.gui.pos.IGuiArea;
import buildcraft.lib.gui.pos.IGuiPosition;

public final class GuiButtonDrawable extends GuiAbstractButton {
    private final ISimpleDrawable drEnabled, drActive, drHovered, drActiveHovered, drDisabled, drDisabledActive;

    public static class Builder {
        public final IGuiArea rect;
        public final ISimpleDrawable enabled;
        public ISimpleDrawable active;
        public ISimpleDrawable hovered;
        public ISimpleDrawable activeHovered;
        public ISimpleDrawable disabled;
        public ISimpleDrawable disabledActive;

        public Builder(IGuiArea rect, ISimpleDrawable enabled) {
            this.rect = rect;
            this.enabled = enabled;
        }
    }

    public GuiButtonDrawable(BuildCraftGui gui, String id, IGuiPosition parent, Builder args) {
        super(gui, id, args.rect.offset(parent));
        this.drEnabled = args.enabled;
        this.drActive = getFirstNonnull(args.active, args.enabled);
        this.drHovered = getFirstNonnull(args.hovered, args.enabled);
        this.drActiveHovered = getFirstNonnull(args.activeHovered, args.hovered, args.active, args.enabled);
        this.drDisabled = getFirstNonnull(args.disabled, args.enabled);
        this.drDisabledActive = getFirstNonnull(args.disabledActive, args.disabled, args.enabled);
    }

    private static ISimpleDrawable getFirstNonnull(ISimpleDrawable... of) {
        for (ISimpleDrawable d : of) {
            if (d != null) {
                return d;
            }
        }
        throw new NullPointerException("No non-null elements found!");
    }

    @Override
    public void drawBackground(GuiGraphicsExtractor graphics, float partialTicks) {
        if (!visible) {
            return;
        }

        // GlStateManager.color(1,1,1,1) and .enableAlpha() have no 1.21 equivalent - there is no
        // global shader colour state or alpha test any more; sprite drawing is always full-colour/
        // alpha-tested per the draw call itself.
        GlStateManager._disableBlend();

        if (enabled) {
            boolean hovered = isMouseOver();
            if (active) {
                if (hovered) {
                    drActiveHovered.drawAt(graphics, this);
                } else {
                    drActive.drawAt(graphics, this);
                }
            } else if (hovered) {
                drHovered.drawAt(graphics, this);
            } else {
                drEnabled.drawAt(graphics, this);
            }
        } else if (active) {
            drDisabledActive.drawAt(graphics, this);
        } else {
            drDisabled.drawAt(graphics, this);
        }
    }
}
