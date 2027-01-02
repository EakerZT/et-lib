package xyz.eaker.etlib.ui.render;

import java.util.Objects;

/**
 * Pure, immutable user-level theme overrides layered on top of any base {@link UITheme}
 * (built-in preset or resource-pack custom theme ID) without mutating the registered base theme.
 */
public record ETThemeOverrides(
        BuiltinTheme builtinTheme,
        boolean useCustomTheme,
        String customThemeId,
        Integer panelTint,
        Integer progressFillTint,
        TriState fluidShowUnit,
        TriState fluidFormatAmount,
        TriState panelTextShadow,
        TriState buttonTextShadow,
        int inactiveTabInset,
        DisabledStyle disabledStyle
) {

    /** Built-in theme presets selectable from a dropdown when {@link #useCustomTheme()} is disabled. */
    public enum BuiltinTheme {
        MODERN_CLEAN(UITheme.MODERN_CLEAN.id()),
        MODERN_DARK_CLEAN(UITheme.MODERN_DARK_CLEAN.id()),
        MODERN(UITheme.MODERN.id()),
        MODERN_DARK(UITheme.MODERN_DARK.id()),
        VANILLA(UITheme.VANILLA.id()),
        DARK(UITheme.DARK.id());

        private final String id;

        BuiltinTheme(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static BuiltinTheme fromId(String id) {
            if (id != null) {
                String trimmed = id.trim();
                for (BuiltinTheme value : values()) {
                    if (value.id.equalsIgnoreCase(trimmed)) {
                        return value;
                    }
                }
            }
            return MODERN_CLEAN;
        }
    }

    public enum TriState {
        THEME_DEFAULT,
        ENABLED,
        DISABLED;

        public Boolean asBooleanOrNull() {
            return switch (this) {
                case THEME_DEFAULT -> null;
                case ENABLED -> Boolean.TRUE;
                case DISABLED -> Boolean.FALSE;
            };
        }
    }

    public enum DisabledStyle {
        /** Follow whatever {@link ThemeSlot#DISABLED_OVERLAY} the active theme configures. */
        THEME_DEFAULT,
        /** Clean flat sunken disabled state with no diagonal hatching overlay. */
        SOLID,
        /** Layer a tiled 45-degree diagonal hatching overlay on disabled controls and slots. */
        HATCHED
    }

    public static final ETThemeOverrides DEFAULT = new ETThemeOverrides(
            BuiltinTheme.MODERN_CLEAN,
            false,
            "",
            null,
            null,
            TriState.THEME_DEFAULT,
            TriState.THEME_DEFAULT,
            TriState.THEME_DEFAULT,
            TriState.THEME_DEFAULT,
            -1,
            DisabledStyle.THEME_DEFAULT
    );

    public ETThemeOverrides {
        builtinTheme = builtinTheme != null ? builtinTheme : BuiltinTheme.MODERN_CLEAN;
        customThemeId = customThemeId != null ? customThemeId.trim() : "";
        fluidShowUnit = fluidShowUnit != null ? fluidShowUnit : TriState.THEME_DEFAULT;
        fluidFormatAmount = fluidFormatAmount != null ? fluidFormatAmount : TriState.THEME_DEFAULT;
        panelTextShadow = panelTextShadow != null ? panelTextShadow : TriState.THEME_DEFAULT;
        buttonTextShadow = buttonTextShadow != null ? buttonTextShadow : TriState.THEME_DEFAULT;
        inactiveTabInset = inactiveTabInset < 0 ? -1 : inactiveTabInset;
        disabledStyle = disabledStyle != null ? disabledStyle : DisabledStyle.THEME_DEFAULT;
    }

    /** Returns the active base theme ID selected by either {@link #customThemeId()} or {@link #builtinTheme()}. */
    public String themeId() {
        if (useCustomTheme && !customThemeId.isEmpty()) {
            return customThemeId;
        }
        return builtinTheme.id();
    }

    public boolean hasCustomOverrides() {
        return panelTint != null
                || progressFillTint != null
                || fluidShowUnit != TriState.THEME_DEFAULT
                || fluidFormatAmount != TriState.THEME_DEFAULT
                || panelTextShadow != TriState.THEME_DEFAULT
                || buttonTextShadow != TriState.THEME_DEFAULT
                || inactiveTabInset >= 0
                || disabledStyle != DisabledStyle.THEME_DEFAULT;
    }

    /**
     * Resolves {@link #themeId()} from {@link UITheme#get(String)} (falling back to {@link #builtinTheme()}
     * and finally {@link UITheme#MODERN_CLEAN}) and applies all active overrides.
     */
    public UITheme resolve() {
        UITheme base = UITheme.get(themeId());
        if (base == null) {
            base = UITheme.get(builtinTheme.id());
        }
        if (base == null) {
            base = UITheme.MODERN_CLEAN;
        }
        return applyTo(base);
    }

    /**
     * Applies all active overrides onto {@code base}. Returns {@code base} directly when no overrides are set.
     */
    public UITheme applyTo(UITheme base) {
        Objects.requireNonNull(base, "base theme must not be null");
        if (!hasCustomOverrides()) {
            return base;
        }
        UITheme.Builder b = UITheme.builder(base.id(), base.name()).parent(base);
        if (panelTint != null) {
            b.tintPanelGroup(panelTint);
        }
        if (progressFillTint != null) {
            b.tint(ThemeSlot.PROGRESS_FILL, progressFillTint);
            b.colorByName("progressFill", progressFillTint);
        }
        if (fluidShowUnit != TriState.THEME_DEFAULT) {
            b.fluidShowUnit(fluidShowUnit == TriState.ENABLED);
        }
        if (fluidFormatAmount != TriState.THEME_DEFAULT) {
            b.fluidFormatAmount(fluidFormatAmount == TriState.ENABLED);
        }
        if (panelTextShadow != TriState.THEME_DEFAULT) {
            b.panelTextShadow(panelTextShadow == TriState.ENABLED);
        }
        if (buttonTextShadow != TriState.THEME_DEFAULT) {
            b.buttonTextShadow(buttonTextShadow == TriState.ENABLED);
        }
        if (inactiveTabInset >= 0) {
            b.inactiveTabInset(inactiveTabInset);
        }
        if (disabledStyle == DisabledStyle.HATCHED) {
            b.texture(ThemeSlot.DISABLED_OVERLAY, UITheme.DEFAULT_DISABLED_HATCH);
        } else if (disabledStyle == DisabledStyle.SOLID) {
            b.texture(ThemeSlot.DISABLED_OVERLAY, null);
        }
        return b.build();
    }

    /**
     * Parses an optional hex color string ({@code #RRGGBB}, {@code #AARRGGBB}, {@code 0xAARRGGBB}).
     * Blank or invalid strings return {@code null}.
     */
    public static Integer parseOptionalColor(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        try {
            if (s.length() == 6) {
                return 0xFF000000 | Integer.parseUnsignedInt(s, 16);
            }
            if (s.length() == 8) {
                return Integer.parseUnsignedInt(s, 16);
            }
        } catch (NumberFormatException ignored) {}
        return null;
    }

    public static String formatOptionalColor(Integer argb) {
        if (argb == null) return "";
        int a = (argb >>> 24) & 0xFF;
        if (a == 0xFF) {
            return String.format("#%06X", argb & 0x00FFFFFF);
        }
        return String.format("#%08X", argb);
    }
}
