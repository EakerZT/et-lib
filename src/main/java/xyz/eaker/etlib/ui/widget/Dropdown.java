package xyz.eaker.etlib.ui.widget;

import xyz.eaker.etlib.ui.core.Constraints;
import xyz.eaker.etlib.ui.core.Insets;
import xyz.eaker.etlib.ui.core.OverlayEntry;
import xyz.eaker.etlib.ui.core.PopoverPlacement;
import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.core.Size;
import xyz.eaker.etlib.ui.core.State;
import xyz.eaker.etlib.ui.core.UICursor;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.core.IUIEvent;
import xyz.eaker.etlib.ui.layout.Column;
import xyz.eaker.etlib.ui.layout.ScrollView;
import xyz.eaker.etlib.ui.render.IDrawable;
import xyz.eaker.etlib.ui.render.TextureSpec;
import xyz.eaker.etlib.ui.render.ThemeSlot;
import xyz.eaker.etlib.ui.render.IUICanvas;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Standard dropdown / combo-box selector backed by {@link xyz.eaker.etlib.ui.core.OverlayStack}.
 * Supports plain {@code String} or platform rich text ({@code Component}) labels, automatic
 * screen-edge flipping, scrollable option lists, and click-outside / ESC dismissal.
 */
public class Dropdown<T> extends UIElement {

    private final State<T> selectedState;
    private final Supplier<List<T>> optionsSupplier;
    private Function<T, ?> labelFormatter = v -> v != null ? v.toString() : "";
    private Consumer<T> onSelect;
    private int itemHeight = 16;
    private int maxPopupHeight = 120;
    private boolean dimBackground = false;
    private OverlayEntry activePopup;

    public Dropdown(State<T> selectedState, List<T> options) {
        this(selectedState, () -> options);
    }

    public Dropdown(State<T> selectedState, Supplier<List<T>> optionsSupplier) {
        this.selectedState = Objects.requireNonNull(selectedState, "selectedState must not be null");
        this.optionsSupplier = Objects.requireNonNull(optionsSupplier, "optionsSupplier must not be null");
        focusable(true);
        size(110, 18);
    }

    public Dropdown<T> labelFormatter(Function<T, ?> formatter) {
        this.labelFormatter = formatter != null ? formatter : v -> v != null ? v.toString() : "";
        return this;
    }

    public Dropdown<T> onSelect(Consumer<T> onSelect) {
        this.onSelect = onSelect;
        return this;
    }

    public Dropdown<T> itemHeight(int height) {
        this.itemHeight = Math.max(12, height);
        return this;
    }

    public Dropdown<T> maxPopupHeight(int height) {
        this.maxPopupHeight = Math.max(itemHeight, height);
        return this;
    }

    public Dropdown<T> dimBackground(boolean dim) {
        this.dimBackground = dim;
        return this;
    }

    public boolean isOpen() {
        return activePopup != null;
    }

    public T selectedValue() {
        return selectedState.get();
    }

    public void close() {
        if (activePopup != null && root != null) {
            OverlayEntry entry = activePopup;
            activePopup = null;
            root.overlays().remove(entry);
        } else {
            activePopup = null;
        }
    }

    public void open() {
        if (root == null || !isEffectivelyEnabled()) return;
        if (activePopup != null) {
            close();
            return;
        }
        List<T> options = optionsSupplier.get();
        if (options == null || options.isEmpty()) return;

        int popupW = Math.max(40, globalRect.width());
        TextureSpec panelSpec = root.theme().texture(ThemeSlot.PANEL);
        Insets popupPad = panelSpec != null
                ? new Insets(
                        Math.max(2, panelSpec.borderLeft()),
                        Math.max(2, panelSpec.borderTop()),
                        Math.max(2, panelSpec.borderRight()),
                        Math.max(2, panelSpec.borderBottom()))
                : Insets.all(2);
        int innerW = Math.max(20, popupW - popupPad.horizontal());
        Column listCol = new Column().gap(1);
        T current = selectedState.peek();

        for (T option : options) {
            boolean isCurrent = Objects.equals(current, option);
            OptionRow<T> row = new OptionRow<>(option, labelFormatter.apply(option), isCurrent, innerW, itemHeight, () -> {
                selectedState.set(option);
                if (onSelect != null) {
                    onSelect.accept(option);
                }
                close();
            });
            listCol.addChild(row);
        }

        int totalContentH = options.size() * itemHeight + Math.max(0, options.size() - 1);
        UIElement popupBody;
        if (totalContentH > maxPopupHeight) {
            ScrollView sv = new ScrollView().scrollStep(itemHeight);
            sv.size(innerW, maxPopupHeight);
            sv.addChild(listCol);
            popupBody = sv;
        } else {
            popupBody = listCol;
        }

        UIElement container = new UIElement()
                .padding(popupPad)
                .background(IDrawable.standardPanel());
        container.addChild(popupBody);

        this.activePopup = root.openPopover(
                this,
                PopoverPlacement.BOTTOM,
                1,
                container,
                dimBackground,
                () -> this.activePopup = null
        );
    }

    @Override
    protected void onUnmount() {
        close();
    }

    @Override
    protected Size onMeasure(Constraints constraints) {
        int w = fixedWidth != null ? fixedWidth : (constraints.hasBoundedWidth() ? Math.min(110, constraints.maxW()) : 110);
        int h = fixedHeight != null ? fixedHeight : 18;
        return new Size(w, h);
    }

    @Override
    public UICursor resolvedCursor() {
        if (cursor != null) return cursor;
        return isEffectivelyEnabled() ? UICursor.POINTER : UICursor.NOT_ALLOWED;
    }

    @Override
    protected void onRender(IUICanvas canvas) {
        var t = canvas.theme();
        boolean active = isEffectivelyEnabled();
        boolean directHover = active && root != null && root.hoveredElement() == this;
        boolean hovered = active && (isOpen() || directHover);
        boolean pressed = directHover && root.pressedElement() == this;
        int x = globalRect.x();
        int y = globalRect.y();
        int w = globalRect.width();
        int h = globalRect.height();
        int tint = effectiveTint();

        boolean drawn;
        if (!active) {
            drawn = canvas.drawThemed(ThemeSlot.BUTTON_DISABLED, x, y, w, h, tint);
        } else if (pressed) {
            drawn = canvas.drawThemed(ThemeSlot.BUTTON_PRESSED, x, y, w, h, tint)
                    || canvas.drawThemed(ThemeSlot.BUTTON_HOVER, x, y, w, h, tint)
                    || canvas.drawThemed(ThemeSlot.BUTTON, x, y, w, h, tint);
        } else {
            String slotKey = hovered ? ThemeSlot.BUTTON_HOVER : ThemeSlot.BUTTON;
            drawn = canvas.drawThemed(slotKey, x, y, w, h, tint);
        }
        if (!drawn) {
            int bg = !active ? t.buttonDisabledBg() : (hovered ? t.buttonHoverBg() : t.buttonBg());
            canvas.drawBevelPanel(x, y, w, h,
                    bg, t.panelLight(), t.panelDark(), t.panelBorder());
        }
        if (!active && w > 4 && h > 4) {
            canvas.drawThemed(ThemeSlot.DISABLED_OVERLAY, x + 2, y + 2, w - 4, h - 4);
        }

        int tc = !active ? t.buttonDisabledText() : (pressed ? t.buttonPressedText() : (hovered ? t.buttonHoverText() : t.buttonText()));
        boolean shadow = active
                ? (pressed ? t.buttonPressedTextShadow() : (hovered ? t.buttonHoverTextShadow() : t.buttonTextShadow()))
                : t.buttonTextShadow();
        int visualH = Math.max(1, canvas.fontHeight() - 1);
        int yOffset = !active ? 0 : (pressed ? t.buttonPressedOffsetY() : (hovered ? t.buttonHoverOffsetY() : t.buttonTextOffsetY()));
        int textY = y + (h - visualH) / 2 + yOffset;

        // Right-side arrow indicator
        String arrow = isOpen() ? "▲" : "▼";
        int arrowW = canvas.measureTextWidth(arrow);
        int arrowX = globalRect.right() - arrowW - 5;
        canvas.drawText(arrow, arrowX, textY, tc, shadow);

        // Left-aligned selected label clipped before the arrow
        Object label = labelFormatter.apply(selectedValue());
        if (label != null) {
            int clipW = Math.max(0, arrowX - (globalRect.x() + 5) - 2);
            if (clipW > 0) {
                canvas.pushScissor(new Rect(globalRect.x() + 5, globalRect.y() + 1, clipW, Math.max(0, globalRect.height() - 2)));
                if (label instanceof String s) {
                    canvas.drawText(s, globalRect.x() + 5, textY, tc, shadow);
                } else {
                    canvas.drawRichText(label, globalRect.x() + 5, textY, tc, shadow);
                }
                canvas.popScissor();
            }
        }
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
            if (root != null) root.playClickSound();
            open();
            click.consume();
            return;
        }
        super.onEvent(event);
    }

    private static final class OptionRow<T> extends UIElement {
        private final Object label;
        private final boolean selected;
        private final Runnable onPick;

        OptionRow(T value, Object label, boolean selected, int width, int height, Runnable onPick) {
            this.label = label;
            this.selected = selected;
            this.onPick = onPick;
            size(width, height);
        }

        @Override
        public UICursor resolvedCursor() {
            return UICursor.POINTER;
        }

        @Override
        protected void onRender(IUICanvas canvas) {
            var t = canvas.theme();
            boolean hovered = root != null && root.hoveredElement() == this;
            if (hovered) {
                if (!canvas.drawThemed(ThemeSlot.DROPDOWN_OPTION_HOVER, globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(), effectiveTint())) {
                    canvas.fillRect(globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(), t.buttonHoverBg());
                }
            } else if (selected) {
                if (!canvas.drawThemed(ThemeSlot.DROPDOWN_OPTION_SELECTED, globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(), effectiveTint())) {
                    canvas.fillRect(globalRect.x(), globalRect.y(), globalRect.width(), globalRect.height(), t.buttonSelectedBg());
                }
            }
            if (label != null) {
                int visualH = Math.max(1, canvas.fontHeight() - 1);
                int ty = globalRect.y() + (globalRect.height() - visualH) / 2;
                int tc = hovered ? t.buttonHoverText() : (selected ? t.buttonSelectedText() : t.textPrimary());
                boolean shadow = hovered ? t.buttonHoverTextShadow() : (selected ? t.buttonTextShadow() : t.panelTextShadow());
                if (label instanceof String s) {
                    canvas.drawText(s, globalRect.x() + 4, ty, tc, shadow);
                } else {
                    canvas.drawRichText(label, globalRect.x() + 4, ty, tc, shadow);
                }
            }
        }

        @Override
        public void onEvent(IUIEvent event) {
            if (event instanceof IUIEvent.MouseDown down && down.button() == 0) {
                down.consume();
                return;
            }
            if (event instanceof IUIEvent.MouseClick click && click.button() == 0) {
                if (root != null) root.playClickSound();
                onPick.run();
                click.consume();
                return;
            }
            super.onEvent(event);
        }
    }
}
