package xyz.eaker.etlib.ui.widget;

import xyz.eaker.etlib.ui.core.Constraints;
import xyz.eaker.etlib.ui.core.IUIEvent;
import xyz.eaker.etlib.ui.core.Reactive;
import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.core.Size;
import xyz.eaker.etlib.ui.core.State;
import xyz.eaker.etlib.ui.core.UICursor;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.render.IDrawable;
import xyz.eaker.etlib.ui.render.IUICanvas;
import xyz.eaker.etlib.ui.render.TextureSpec;
import xyz.eaker.etlib.ui.render.ThemeSlot;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Dedicated two-state boolean toggle button widget supporting both text toggles and compact icon toggles.
 *
 * <p>Uses dedicated toggle ON theme slots ({@link ThemeSlot#TOGGLE_ON}, {@link ThemeSlot#TOGGLE_ON_HOVER},
 * {@link ThemeSlot#ICON_TOGGLE_ON}, {@link ThemeSlot#ICON_TOGGLE_ON_HOVER}) with automatic fallback to
 * selected button slots for themes that do not define separate toggle artwork.
 */
public class ToggleButton extends UIElement {

    private final State<Boolean> state;
    private BooleanSupplier externalGetter;
    private Consumer<Boolean> onChange;

    private boolean iconMode = false;
    private Supplier<IDrawable> iconSupplier;
    private int iconPadding = 0;
    private Integer iconWidth;
    private Integer iconHeight;
    private boolean centered = false;

    private Supplier<String> textSupplier;
    private Supplier<?> richTextSupplier;
    private Reactive.Effect textEffect;
    private Object lastTrackedText;
    private Integer textColor;
    private Boolean textShadowOverride;
    private boolean playSoundOnClick = true;

    public ToggleButton(State<Boolean> state) {
        this.state = Objects.requireNonNull(state, "state must not be null");
        height(18);
    }

    public ToggleButton(BooleanSupplier getter, Consumer<Boolean> onChange) {
        this.state = null;
        this.externalGetter = Objects.requireNonNull(getter, "getter must not be null");
        this.onChange = onChange;
        height(18);
    }

    public static ToggleButton ofIcon(State<Boolean> state, IDrawable icon) {
        ToggleButton b = new ToggleButton(state);
        b.iconMode = true;
        b.size(18, 18);
        b.icon(icon);
        return b;
    }

    public static ToggleButton ofIcon(State<Boolean> state, IDrawable onIcon, IDrawable offIcon) {
        ToggleButton b = new ToggleButton(state);
        b.iconMode = true;
        b.size(18, 18);
        b.icon(() -> b.isOn() ? onIcon : offIcon);
        return b;
    }

    public static ToggleButton ofIcon(BooleanSupplier getter, Consumer<Boolean> onChange, IDrawable icon) {
        ToggleButton b = new ToggleButton(getter, onChange);
        b.iconMode = true;
        b.size(18, 18);
        b.icon(icon);
        return b;
    }

    public static ToggleButton ofIcon(BooleanSupplier getter, Consumer<Boolean> onChange, IDrawable onIcon, IDrawable offIcon) {
        ToggleButton b = new ToggleButton(getter, onChange);
        b.iconMode = true;
        b.size(18, 18);
        b.icon(() -> b.isOn() ? onIcon : offIcon);
        return b;
    }

    public boolean isOn() {
        if (state != null) {
            Boolean v = state.get();
            return v != null && v;
        }
        return externalGetter != null && externalGetter.getAsBoolean();
    }

    public void toggle() {
        boolean next = !isOn();
        if (state != null) {
            state.set(next);
        }
        if (onChange != null) {
            onChange.accept(next);
        }
    }

    public ToggleButton onChange(Consumer<Boolean> onChange) {
        this.onChange = onChange;
        return this;
    }

    public ToggleButton text(String text) {
        this.iconMode = false;
        this.richTextSupplier = null;
        this.textSupplier = () -> text;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton text(String onText, String offText) {
        this.iconMode = false;
        this.richTextSupplier = null;
        this.textSupplier = () -> isOn() ? onText : offText;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton text(Supplier<String> supplier) {
        this.iconMode = false;
        this.richTextSupplier = null;
        this.textSupplier = supplier;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton richText(Object component) {
        this.iconMode = false;
        this.textSupplier = null;
        this.richTextSupplier = () -> component;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton richText(Object onComponent, Object offComponent) {
        this.iconMode = false;
        this.textSupplier = null;
        this.richTextSupplier = () -> isOn() ? onComponent : offComponent;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton richText(Supplier<?> supplier) {
        this.iconMode = false;
        this.textSupplier = null;
        this.richTextSupplier = supplier;
        rebindTextEffect();
        markLayoutDirty();
        return this;
    }

    public ToggleButton icon(IDrawable icon) {
        this.iconMode = true;
        this.iconSupplier = icon != null ? () -> icon : null;
        return this;
    }

    /** Declares a full-color icon texture that renders untouched across all themes. */
    public ToggleButton iconColor(TextureSpec spec) {
        return icon(spec != null ? IDrawable.color(spec) : null);
    }

    /** Declares a monochrome white mask icon texture that automatically adapts its tint to light/dark themes and toggle states. */
    public ToggleButton iconMask(TextureSpec spec) {
        return icon(spec != null ? IDrawable.mask(spec) : null);
    }

    /** Declares separate ON/OFF monochrome white mask icon textures. */
    public ToggleButton iconMask(TextureSpec onSpec, TextureSpec offSpec) {
        return icon(
                onSpec != null ? IDrawable.mask(onSpec) : null,
                offSpec != null ? IDrawable.mask(offSpec) : null
        );
    }

    public ToggleButton icon(IDrawable onIcon, IDrawable offIcon) {
        this.iconMode = true;
        this.iconSupplier = () -> isOn() ? onIcon : offIcon;
        return this;
    }

    public ToggleButton icon(Supplier<IDrawable> iconSupplier) {
        this.iconMode = true;
        this.iconSupplier = iconSupplier;
        return this;
    }

    public IDrawable currentIcon() {
        return iconSupplier != null ? iconSupplier.get() : null;
    }

    public boolean isIconMode() {
        return iconMode;
    }

    public ToggleButton iconPadding(int padding) {
        this.iconPadding = Math.max(0, padding);
        return this;
    }

    public ToggleButton iconSize(int width, int height) {
        this.iconWidth = Math.max(1, width);
        this.iconHeight = Math.max(1, height);
        return this;
    }

    public ToggleButton center() {
        return center(true);
    }

    public ToggleButton center(boolean centered) {
        this.centered = centered;
        return this;
    }

    public ToggleButton textColor(int argb) {
        this.textColor = argb;
        return this;
    }

    public ToggleButton textShadow(boolean shadow) {
        this.textShadowOverride = shadow;
        return this;
    }

    public ToggleButton playSoundOnClick(boolean playSound) {
        this.playSoundOnClick = playSound;
        return this;
    }

    @Override
    public ToggleButton enabled(boolean enabled) {
        super.enabled(enabled);
        return this;
    }

    @Override
    public ToggleButton enabledWhen(BooleanSupplier condition) {
        super.enabledWhen(condition);
        return this;
    }

    @Override
    protected void onMount() {
        rebindTextEffect();
    }

    @Override
    protected void onUnmount() {
        if (textEffect != null) {
            textEffect.dispose();
            textEffect = null;
        }
        lastTrackedText = null;
    }

    private void rebindTextEffect() {
        if (textEffect != null) {
            textEffect.dispose();
            textEffect = null;
        }
        lastTrackedText = null;
        if (root == null || (textSupplier == null && richTextSupplier == null)) return;
        textEffect = Reactive.effect(() -> {
            Object now = currentTextContent();
            if (lastTrackedText != null && !Objects.equals(lastTrackedText, now)) {
                if (fixedWidth == null) {
                    markLayoutDirty();
                }
            }
            lastTrackedText = now;
        });
    }

    private Object currentTextContent() {
        if (richTextSupplier != null) return richTextSupplier.get();
        return textSupplier != null ? textSupplier.get() : null;
    }

    @Override
    protected Size onMeasure(Constraints constraints) {
        if (iconMode) {
            return new Size(18, 18);
        }
        Object content = currentTextContent();
        if (content != null) {
            if (content instanceof String text) {
                if (!text.isEmpty()) {
                    int tw = root != null ? root.measureTextWidth(text) : text.length() * 6;
                    return new Size(Math.max(20, tw + 12), 18);
                }
            } else {
                int tw = root != null ? root.measureRichTextWidth(content) : content.toString().length() * 6;
                if (tw > 0) {
                    return new Size(Math.max(20, tw + 12), 18);
                }
            }
        }
        return new Size(20, 18);
    }

    @Override
    public UICursor resolvedCursor() {
        if (cursor != null) return cursor;
        return isEffectivelyEnabled() ? UICursor.POINTER : UICursor.NOT_ALLOWED;
    }

    public Rect resolveIconRect() {
        if (centered) {
            int iw = iconWidth != null ? iconWidth : Math.min(16, globalRect.width());
            int ih = iconHeight != null ? iconHeight : Math.min(16, globalRect.height());
            int ix = globalRect.x() + (globalRect.width() - iw) / 2;
            int iy = globalRect.y() + (globalRect.height() - ih) / 2;
            return new Rect(ix, iy, iw, ih);
        }
        if (iconWidth != null && iconHeight != null) {
            int ix = globalRect.x() + (globalRect.width() - iconWidth) / 2;
            int iy = globalRect.y() + (globalRect.height() - iconHeight) / 2;
            return new Rect(ix, iy, iconWidth, iconHeight);
        }
        if (iconPadding > 0) {
            int iw = Math.max(0, globalRect.width() - iconPadding * 2);
            int ih = Math.max(0, globalRect.height() - iconPadding * 2);
            return new Rect(globalRect.x() + iconPadding, globalRect.y() + iconPadding, iw, ih);
        }
        return globalRect;
    }

    @Override
    protected void onRender(IUICanvas canvas) {
        var t = canvas.theme();
        boolean active = isEffectivelyEnabled();
        boolean on = isOn();
        boolean hovered = active && root != null && root.hoveredElement() == this;
        boolean pressed = hovered && root.pressedElement() == this;
        int x = globalRect.x();
        int y = globalRect.y();
        int w = globalRect.width();
        int h = globalRect.height();
        int tint = effectiveTint();

        boolean usedDedicatedToggleTex = false;
        if (background == null) {
            boolean drawn;
            if (iconMode) {
                if (!active) {
                    drawn = canvas.drawThemed(ThemeSlot.ICON_BUTTON_DISABLED, x, y, w, h, tint);
                } else if (on) {
                    if (hovered) {
                        usedDedicatedToggleTex = canvas.drawThemed(ThemeSlot.ICON_TOGGLE_ON_HOVER, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.ICON_TOGGLE_ON, x, y, w, h, tint);
                        drawn = usedDedicatedToggleTex
                                || canvas.drawThemed(ThemeSlot.ICON_BUTTON_SELECTED_HOVER, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.ICON_BUTTON_SELECTED, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.ICON_BUTTON_HOVER, x, y, w, h, tint);
                    } else {
                        usedDedicatedToggleTex = canvas.drawThemed(ThemeSlot.ICON_TOGGLE_ON, x, y, w, h, tint);
                        drawn = usedDedicatedToggleTex
                                || canvas.drawThemed(ThemeSlot.ICON_BUTTON_SELECTED, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.ICON_BUTTON, x, y, w, h, tint);
                    }
                } else if (pressed) {
                    drawn = canvas.drawThemed(ThemeSlot.ICON_BUTTON_PRESSED, x, y, w, h, tint)
                            || canvas.drawThemed(ThemeSlot.ICON_BUTTON_HOVER, x, y, w, h, tint)
                            || canvas.drawThemed(ThemeSlot.ICON_BUTTON, x, y, w, h, tint);
                } else {
                    drawn = canvas.drawThemed(hovered ? ThemeSlot.ICON_BUTTON_HOVER : ThemeSlot.ICON_BUTTON, x, y, w, h, tint);
                }
            } else {
                if (!active) {
                    drawn = canvas.drawThemed(ThemeSlot.BUTTON_DISABLED, x, y, w, h, tint);
                } else if (on) {
                    if (hovered) {
                        usedDedicatedToggleTex = canvas.drawThemed(ThemeSlot.TOGGLE_ON_HOVER, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.TOGGLE_ON, x, y, w, h, tint);
                        drawn = usedDedicatedToggleTex
                                || canvas.drawThemed(ThemeSlot.BUTTON_SELECTED_HOVER, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.BUTTON_SELECTED, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.BUTTON_HOVER, x, y, w, h, tint);
                    } else {
                        usedDedicatedToggleTex = canvas.drawThemed(ThemeSlot.TOGGLE_ON, x, y, w, h, tint);
                        drawn = usedDedicatedToggleTex
                                || canvas.drawThemed(ThemeSlot.BUTTON_SELECTED, x, y, w, h, tint)
                                || canvas.drawThemed(ThemeSlot.BUTTON, x, y, w, h, tint);
                    }
                } else if (pressed) {
                    drawn = canvas.drawThemed(ThemeSlot.BUTTON_PRESSED, x, y, w, h, tint)
                            || canvas.drawThemed(ThemeSlot.BUTTON_HOVER, x, y, w, h, tint)
                            || canvas.drawThemed(ThemeSlot.BUTTON, x, y, w, h, tint);
                } else {
                    drawn = canvas.drawThemed(hovered ? ThemeSlot.BUTTON_HOVER : ThemeSlot.BUTTON, x, y, w, h, tint);
                }
            }
            if (!drawn) {
                int bg = !active ? t.buttonDisabledBg() : (on ? t.buttonSelectedBg() : (hovered ? t.buttonHoverBg() : t.buttonBg()));
                int topLight = (on || pressed) ? t.panelDark() : t.panelLight();
                int bottomDark = (on || pressed) ? t.panelLight() : t.panelDark();
                canvas.drawBevelPanel(x, y, w, h, bg, topLight, bottomDark, t.panelBorder());
            }
        }

        if (!active && w > 4 && h > 4) {
            canvas.drawThemed(ThemeSlot.DISABLED_OVERLAY, x + 2, y + 2, w - 4, h - 4);
        }

        boolean depressed = active && (on || pressed);
        if (iconMode) {
            IDrawable activeIcon = currentIcon();
            if (activeIcon != null) {
                Rect iconRect = resolveIconRect();
                int yOffset = resolveSafeIconOffsetY(iconRect, globalRect, t, active, hovered, depressed);
                if (yOffset != 0) {
                    iconRect = new Rect(iconRect.x(), iconRect.y() + yOffset, iconRect.width(), iconRect.height());
                }
                int themeFg = !active
                        ? t.iconDisabledColor()
                        : ((on && !usedDedicatedToggleTex) ? t.buttonSelectedText() : t.iconColor());
                int fgColor = (active && textColor != null) ? textColor : themeFg;
                boolean fgShadow = textShadowOverride != null ? textShadowOverride : t.buttonTextShadow();
                activeIcon.draw(canvas, iconRect, fgColor, fgShadow);
            }
            return;
        }

        Object content = currentTextContent();
        if (content != null) {
            int themeText;
            if (!active) {
                themeText = t.buttonDisabledText();
            } else if (hovered || (pressed && !on)) {
                themeText = pressed && !on ? t.buttonPressedText() : t.buttonHoverText();
            } else if (on) {
                themeText = usedDedicatedToggleTex ? t.buttonText() : t.buttonSelectedText();
            } else {
                themeText = t.buttonText();
            }
            int finalColor = (active && textColor != null) ? textColor : themeText;
            boolean defaultShadow = !active
                    ? t.buttonTextShadow()
                    : (pressed && !on ? t.buttonPressedTextShadow()
                    : (hovered ? t.buttonHoverTextShadow() : t.buttonTextShadow()));
            boolean drawShadow = textShadowOverride != null ? textShadowOverride : defaultShadow;
            int visualH = Math.max(1, canvas.fontHeight() - 1);
            int yOffset = !active ? 0 : (depressed ? t.buttonPressedOffsetY() : (hovered ? t.buttonHoverOffsetY() : t.buttonTextOffsetY()));
            if (content instanceof String text) {
                if (!text.isEmpty()) {
                    int tw = canvas.measureTextWidth(text);
                    int tx = x + (w - tw) / 2;
                    int ty = y + (h - visualH) / 2 + yOffset;
                    canvas.drawText(text, tx, ty, finalColor, drawShadow);
                }
            } else {
                int tw = canvas.measureRichTextWidth(content);
                int tx = x + (w - tw) / 2;
                int ty = y + (h - visualH) / 2 + yOffset;
                canvas.drawRichText(content, tx, ty, finalColor, drawShadow);
            }
        }
    }

    static int resolveSafeIconOffsetY(Rect iconRect, Rect buttonRect, xyz.eaker.etlib.ui.render.UITheme t,
                                      boolean active, boolean hovered, boolean depressed) {
        if (!active) return 0;
        // When icon has at least 1px top margin inside the button even after negative rest offset, use theme offsets directly.
        if (iconRect.y() + t.buttonTextOffsetY() >= buttonRect.y() + 1) {
            return depressed ? t.buttonPressedOffsetY() : (hovered ? t.buttonHoverOffsetY() : t.buttonTextOffsetY());
        }
        // Tight icons (e.g. 16x16 inside 16x16) must not shift upward into the top border; shift down by press delta when depressed.
        int pressDelta = Math.max(0, t.buttonPressedOffsetY() - t.buttonTextOffsetY());
        return depressed ? pressDelta : 0;
    }

    @Override
    public void onEvent(IUIEvent event) {
        if (!isEffectivelyEnabled()) {
            if (event instanceof IUIEvent.MouseDown || event instanceof IUIEvent.MouseClick) {
                event.consume();
            }
            return;
        }
        if (event instanceof IUIEvent.MouseDown down && down.button() == 0) {
            down.consume();
            return;
        }
        if (event instanceof IUIEvent.MouseClick click && click.button() == 0) {
            if (playSoundOnClick && root != null) {
                root.playClickSound();
            }
            toggle();
            if (onClick != null) {
                onClick.accept(click);
            }
            click.consume();
            return;
        }
        super.onEvent(event);
    }
}
