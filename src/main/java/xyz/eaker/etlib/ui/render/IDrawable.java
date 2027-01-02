package xyz.eaker.etlib.ui.render;

import xyz.eaker.etlib.ui.core.Rect;

@FunctionalInterface
public interface IDrawable {

    void draw(IUICanvas canvas, Rect bounds);

    /**
     * Tint-aware draw hook invoked by buttons/toggles for theme-adaptive monochrome mask icons.
     * Color icons (the default) ignore {@code tintArgb} and render untouched via {@link #draw(IUICanvas, Rect)}.
     */
    default void draw(IUICanvas canvas, Rect bounds, int tintArgb) {
        draw(canvas, bounds);
    }

    /**
     * Tint- and shadow-aware draw hook invoked by buttons/toggles for theme-adaptive monochrome mask icons.
     * Color icons ignore both {@code tintArgb} and {@code shadow}.
     */
    default void draw(IUICanvas canvas, Rect bounds, int tintArgb, boolean shadow) {
        draw(canvas, bounds, tintArgb);
    }

    /**
     * Computes Minecraft's standard 1/4-brightness drop-shadow ARGB color (e.g. {@code #FFFFFFFF -> #FF3F3F3F}).
     */
    static int shadowColor(int argb) {
        int a = argb & 0xFF000000;
        int r = ((argb >>> 16) & 0xFF) >> 2;
        int g = ((argb >>> 8) & 0xFF) >> 2;
        int b = (argb & 0xFF) >> 2;
        return a | (r << 16) | (g << 8) | b;
    }

    static IDrawable solid(int argb) {
        return (canvas, r) -> canvas.fillRect(r.x(), r.y(), r.width(), r.height(), argb);
    }

    static IDrawable standardPanel() {
        return (canvas, r) -> canvas.drawStandardPanel(r.x(), r.y(), r.width(), r.height());
    }

    static IDrawable standardPanel(int tintArgb) {
        return (canvas, r) -> canvas.drawStandardPanel(r.x(), r.y(), r.width(), r.height(), tintArgb);
    }

    static IDrawable slot() {
        return (canvas, r) -> canvas.drawSlotBackground(r.x(), r.y(), r.width(), r.height());
    }

    static IDrawable insetPanel() {
        return insetPanel(0);
    }

    static IDrawable insetPanel(int fillColor) {
        return (canvas, r) -> canvas.drawInsetPanel(r.x(), r.y(), r.width(), r.height(), fillColor);
    }

    static IDrawable tooltipBackground() {
        return (canvas, r) -> canvas.drawTooltipBackground(r.x(), r.y(), r.width(), r.height());
    }

    static IDrawable texture(TextureSpec spec) {
        return texture(spec, 0xFFFFFFFF);
    }

    /** Explicit alias of {@link #texture(TextureSpec)} for full-color icons that must render untouched across themes. */
    static IDrawable color(TextureSpec spec) {
        return texture(spec, 0xFFFFFFFF);
    }

    static IDrawable texture(TextureSpec spec, int tintArgb) {
        return (canvas, r) -> canvas.drawTexture(spec, r.x(), r.y(), r.width(), r.height(), tintArgb);
    }

    /**
     * Creates a theme-adaptive monochrome mask icon (drawn from a pure-white alpha mask texture).
     * Automatically adopts the active theme & button foreground color (dark on light themes,
     * bright on dark themes, dark on ice-blue hover, muted when disabled) and renders a 1px drop shadow
     * only when the active state enables text shadow.
     */
    static IDrawable mask(TextureSpec spec) {
        return new IDrawable() {
            @Override
            public void draw(IUICanvas canvas, Rect r) {
                canvas.drawTexture(spec, r.x(), r.y(), r.width(), r.height(), canvas.theme().textPrimary());
            }

            @Override
            public void draw(IUICanvas canvas, Rect r, int tintArgb) {
                canvas.drawTexture(spec, r.x(), r.y(), r.width(), r.height(), tintArgb);
            }

            @Override
            public void draw(IUICanvas canvas, Rect r, int tintArgb, boolean shadow) {
                if (shadow) {
                    canvas.drawTexture(spec, r.x() + 1, r.y() + 1, r.width(), r.height(), shadowColor(tintArgb));
                }
                canvas.drawTexture(spec, r.x(), r.y(), r.width(), r.height(), tintArgb);
            }
        };
    }

    static IDrawable themed(String slotKey) {
        return themed(slotKey, 0xFFFFFFFF);
    }

    static IDrawable themed(String slotKey, int extraTintArgb) {
        return (canvas, r) -> canvas.drawThemed(slotKey, r.x(), r.y(), r.width(), r.height(), extraTintArgb);
    }

    static IDrawable bordered(int bgColor, int borderColor) {
        return (canvas, r) -> {
            canvas.fillRect(r.x(), r.y(), r.width(), r.height(), bgColor);
            canvas.drawBorder(r.x(), r.y(), r.width(), r.height(), borderColor);
        };
    }
}
