package xyz.eaker.etlib.ui.widget;

import xyz.eaker.etlib.ui.core.Constraints;
import xyz.eaker.etlib.ui.core.Size;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.layout.Stack;
import xyz.eaker.etlib.ui.render.IUICanvas;
import xyz.eaker.etlib.ui.render.ThemeSlot;
import xyz.eaker.etlib.ui.render.UITheme;

/**
 * General-purpose recessed inset container with a 1px beveled border
 * ({@link UITheme#slotDark()} on top/left, {@link UITheme#slotLight()} on bottom/right)
 * and transparent interior by default.
 *
 * <p>Follows standard border-box sizing:
 * <ul>
 *   <li>Setting {@code size(w, h)} on {@code InsetPanel} constrains the outer frame to {@code w x h}
 *       and stretches children into the inner {@code (w - 2*borderWidth) x (h - 2*borderWidth)} area.</li>
 *   <li>Leaving {@code InsetPanel} unsized wraps its children tightly and adds {@code padding} (default 1px)
 *       around their measured dimensions.</li>
 * </ul>
 */
public class InsetPanel extends Stack {

    private int borderWidth = 1;
    private int fillColor = 0;
    private boolean useThemeSlotBg = false;
    private Integer darkBorderColor;
    private Integer lightBorderColor;

    public InsetPanel() {
        padding(1);
    }

    public InsetPanel(UIElement... children) {
        this();
        addChildren(children);
    }

    /**
     * Sets the border thickness in pixels (default {@code 1}) and updates padding to match.
     */
    public InsetPanel borderWidth(int borderWidth) {
        int bw = Math.max(0, borderWidth);
        this.borderWidth = bw;
        padding(bw);
        return this;
    }

    public int borderWidth() {
        return borderWidth;
    }

    /**
     * Sets an optional interior fill color (ARGB). Pass {@code 0} for transparent (default).
     */
    public InsetPanel fillColor(int argb) {
        this.fillColor = argb;
        this.useThemeSlotBg = false;
        return this;
    }

    public int fillColor() {
        return fillColor;
    }

    /**
     * Fills the interior with the active {@link UITheme#slotBg()} color.
     */
    public InsetPanel themeSlotBackground() {
        this.useThemeSlotBg = true;
        return this;
    }

    /**
     * Overrides the default theme {@code slotDark} / {@code slotLight} border colors.
     */
    public InsetPanel borderColors(int darkColor, int lightColor) {
        this.darkBorderColor = darkColor;
        this.lightBorderColor = lightColor;
        return this;
    }

    /**
     * Resets border colors back to the active {@link UITheme}.
     */
    public InsetPanel resetBorderColors() {
        this.darkBorderColor = null;
        this.lightBorderColor = null;
        return this;
    }

    @Override
    protected Size onMeasure(Constraints constraints) {
        Constraints inner = constraints.deflate(padding);
        boolean tightW = inner.hasBoundedWidth() && inner.minW() == inner.maxW();
        boolean tightH = inner.hasBoundedHeight() && inner.minH() == inner.maxH();
        int maxW = 0;
        int maxH = 0;
        for (UIElement child : children) {
            if (!child.isVisible()) continue;
            int childMaxW = inner.hasBoundedWidth() ? Math.max(0, inner.maxW() - child.margin().horizontal()) : Constraints.UNBOUNDED;
            int childMaxH = inner.hasBoundedHeight() ? Math.max(0, inner.maxH() - child.margin().vertical()) : Constraints.UNBOUNDED;
            int childMinW = tightW ? childMaxW : 0;
            int childMinH = tightH ? childMaxH : 0;
            Size s = child.measure(new Constraints(childMinW, childMaxW, childMinH, childMaxH));
            maxW = Math.max(maxW, s.width() + child.margin().horizontal());
            maxH = Math.max(maxH, s.height() + child.margin().vertical());
        }
        return new Size(maxW + padding.horizontal(), maxH + padding.vertical());
    }

    @Override
    protected void onRender(IUICanvas canvas) {
        if (background != null) return;
        UITheme t = canvas.theme();
        boolean useDefaultFrame = darkBorderColor == null && lightBorderColor == null
                && fillColor == 0 && !useThemeSlotBg && borderWidth == 1;
        if (useDefaultFrame && canvas.drawThemed(ThemeSlot.INSET_PANEL, globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(), effectiveTint())) {
            return;
        }
        int fill = useThemeSlotBg ? t.slotBg() : fillColor;
        int dark = darkBorderColor != null ? darkBorderColor : t.slotDark();
        int light = lightBorderColor != null ? lightBorderColor : t.slotLight();
        canvas.drawInsetPanel(
                globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(),
                fill, dark, light, borderWidth
        );
    }
}
