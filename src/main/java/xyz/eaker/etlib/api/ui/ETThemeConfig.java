package xyz.eaker.etlib.api.ui;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import xyz.eaker.etlib.ui.render.ETThemeOverrides;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.BuiltinTheme;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.DisabledStyle;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.TriState;
import xyz.eaker.etlib.ui.render.UITheme;

/**
 * Client-side persistent theme configuration ({@code etlib-client.toml}) allowing users to pick a
 * built-in {@link BuiltinTheme} preset or enable a custom resource-pack/mod theme ID and layer
 * lightweight visual overrides on top.
 */
public final class ETThemeConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue USE_CUSTOM_THEME;
    public static final ModConfigSpec.EnumValue<BuiltinTheme> BUILTIN_THEME;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_THEME_ID;
    public static final ModConfigSpec.ConfigValue<String> PANEL_TINT;
    public static final ModConfigSpec.ConfigValue<String> PROGRESS_FILL_TINT;
    public static final ModConfigSpec.EnumValue<TriState> FLUID_SHOW_UNIT;
    public static final ModConfigSpec.EnumValue<TriState> FLUID_FORMAT_AMOUNT;
    public static final ModConfigSpec.EnumValue<TriState> PANEL_TEXT_SHADOW;
    public static final ModConfigSpec.EnumValue<TriState> BUTTON_TEXT_SHADOW;
    public static final ModConfigSpec.IntValue INACTIVE_TAB_INSET;
    public static final ModConfigSpec.EnumValue<DisabledStyle> DISABLED_STYLE;

    private static volatile boolean loaded = false;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("ETLib UI theme selection and user-level appearance overrides.").push("theme");

        USE_CUSTOM_THEME = b.comment("Enable custom theme ID input (for resource-pack or mod themes). When disabled, builtinTheme is used.")
                .define("useCustomTheme", false);

        BUILTIN_THEME = b.comment("Built-in UI theme preset used when useCustomTheme is disabled.")
                .defineEnum("builtinTheme", BuiltinTheme.MODERN_CLEAN);

        CUSTOM_THEME_ID = b.comment("Custom theme ID loaded from resource packs or mods (active only when useCustomTheme is true).")
                .define("customThemeId", "");

        PANEL_TINT = b.comment("Optional multiplicative panel tint override (#RRGGBB or #AARRGGBB). Leave empty to follow the active theme.")
                .define("panelTint", "");

        PROGRESS_FILL_TINT = b.comment("Optional progress bar fill color override (#RRGGBB or #AARRGGBB). Leave empty to follow the active theme.")
                .define("progressFillTint", "");

        FLUID_SHOW_UNIT = b.comment("Whether FluidSlotWidget appends the 'mB' suffix (THEME_DEFAULT / ENABLED / DISABLED).")
                .defineEnum("fluidShowUnit", TriState.THEME_DEFAULT);

        FLUID_FORMAT_AMOUNT = b.comment("Whether FluidSlotWidget compacts large mB counts into K/M/G (THEME_DEFAULT / ENABLED / DISABLED).")
                .defineEnum("fluidFormatAmount", TriState.THEME_DEFAULT);

        PANEL_TEXT_SHADOW = b.comment("Override panel/label drop shadow (THEME_DEFAULT / ENABLED / DISABLED).")
                .defineEnum("panelTextShadow", TriState.THEME_DEFAULT);

        BUTTON_TEXT_SHADOW = b.comment("Override button/slider label drop shadow (THEME_DEFAULT / ENABLED / DISABLED).")
                .defineEnum("buttonTextShadow", TriState.THEME_DEFAULT);

        INACTIVE_TAB_INSET = b.comment("Override how many pixels inactive WindowFrame tabs recess inward (-1 = follow theme, 0..8).")
                .defineInRange("inactiveTabInset", -1, -1, 8);

        DISABLED_STYLE = b.comment("Visual style for disabled controls and slots (THEME_DEFAULT / SOLID / HATCHED).")
                .defineEnum("disabledStyle", DisabledStyle.THEME_DEFAULT);

        b.pop();
        SPEC = b.build();
    }

    private ETThemeConfig() {}

    public static boolean isLoaded() {
        return loaded && SPEC.isLoaded();
    }

    public static ETThemeOverrides currentOverrides() {
        if (!isLoaded()) {
            return ETThemeOverrides.DEFAULT;
        }
        return new ETThemeOverrides(
                BUILTIN_THEME.get(),
                USE_CUSTOM_THEME.get(),
                CUSTOM_THEME_ID.get(),
                ETThemeOverrides.parseOptionalColor(PANEL_TINT.get()),
                ETThemeOverrides.parseOptionalColor(PROGRESS_FILL_TINT.get()),
                FLUID_SHOW_UNIT.get(),
                FLUID_FORMAT_AMOUNT.get(),
                PANEL_TEXT_SHADOW.get(),
                BUTTON_TEXT_SHADOW.get(),
                INACTIVE_TAB_INSET.get(),
                DISABLED_STYLE.get()
        );
    }

    /**
     * Persists the provided overrides into {@code etlib-client.toml} and updates {@link UITheme#global()}.
     */
    public static void saveAndApply(ETThemeOverrides overrides) {
        ETThemeOverrides effective = overrides != null ? overrides : ETThemeOverrides.DEFAULT;
        if (isLoaded()) {
            USE_CUSTOM_THEME.set(effective.useCustomTheme());
            BUILTIN_THEME.set(effective.builtinTheme());
            CUSTOM_THEME_ID.set(effective.customThemeId());
            PANEL_TINT.set(ETThemeOverrides.formatOptionalColor(effective.panelTint()));
            PROGRESS_FILL_TINT.set(ETThemeOverrides.formatOptionalColor(effective.progressFillTint()));
            FLUID_SHOW_UNIT.set(effective.fluidShowUnit());
            FLUID_FORMAT_AMOUNT.set(effective.fluidFormatAmount());
            PANEL_TEXT_SHADOW.set(effective.panelTextShadow());
            BUTTON_TEXT_SHADOW.set(effective.buttonTextShadow());
            INACTIVE_TAB_INSET.set(effective.inactiveTabInset());
            DISABLED_STYLE.set(effective.disabledStyle());
            SPEC.save();
        }
        UITheme.setGlobal(effective.resolve());
    }

    public static void applyIfLoaded() {
        if (isLoaded()) {
            UITheme.setGlobal(currentOverrides().resolve());
        }
    }

    public static void onConfigLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) {
            loaded = true;
            UITheme.setGlobal(currentOverrides().resolve());
        }
    }

    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            loaded = true;
            UITheme.setGlobal(currentOverrides().resolve());
        }
    }
}
