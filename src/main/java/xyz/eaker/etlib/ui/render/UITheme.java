package xyz.eaker.etlib.ui.render;

import xyz.eaker.etlib.ui.core.State;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Immutable texture + tint + semantic color theme for ETLib.
 *
 * <p>Each theme maps {@link ThemeSlot} keys (or custom mod keys) to optional {@link TextureSpec}
 * definitions and multiplicative ARGB tint colors. When a slot has no texture configured,
 * {@link IUICanvas} seamlessly falls back to procedural 3D bevel rendering using the semantic palette.
 */
public final class UITheme {

    private static final String TEX_ROOT = "etlib:textures/gui/theme/";
    private static final String COMMON_TEX_ROOT = TEX_ROOT + "common/";
    private static final String VANILLA_TEX_ROOT = TEX_ROOT + "vanilla/";
    private static final String MODERN_TEX_ROOT = TEX_ROOT + "modern/";
    private static final String MODERN_DARK_TEX_ROOT = TEX_ROOT + "modern_dark/";
    private static final String MODERN_CLEAN_TEX_ROOT = TEX_ROOT + "modern_clean/";
    private static final String MODERN_DARK_CLEAN_TEX_ROOT = TEX_ROOT + "modern_dark_clean/";

    /** Built-in seamless 8x8 45-degree diagonal hatching overlay for disabled controls/slots. */
    public static final TextureSpec DEFAULT_DISABLED_HATCH = TextureSpec.tiled(COMMON_TEX_ROOT + "disabled_hatch_overlay.png", 8, 8);

    private final String id;
    private final String name;
    private final Map<String, TextureSpec> textures;
    private final Map<String, Integer> tints;

    // Fallback & semantic palette colors
    private final int panelBg;
    private final int panelLight;
    private final int panelDark;
    private final int panelBorder;
    private final int tabInactiveBg;
    private final int slotBg;
    private final int slotDark;
    private final int slotLight;
    private final int buttonBg;
    private final int buttonHoverBg;
    private final int buttonSelectedBg;
    private final int buttonDisabledBg;
    private final int buttonText;
    private final int buttonHoverText;
    private final int buttonPressedText;
    private final int buttonSelectedText;
    private final int buttonDisabledText;
    private final int iconColor;
    private final int iconDisabledColor;
    private final int textPrimary;
    private final int textSecondary;
    private final int textMuted;
    private final int textAccent;
    private final int textSuccess;
    private final int textWarning;
    private final int textDanger;
    private final int textOnDark;
    private final int inputBg;
    private final int inputBorder;
    private final int inputFocusBorder;
    private final int inputText;
    private final int inputPlaceholder;
    private final int inputSelection;
    private final int progressTrack;
    private final int progressFill;
    private final int popoverBackdrop;
    private final int modalBackdrop;
    private final int tooltipBg;
    private final int tooltipBorder;
    private final int tooltipText;
    private final int tooltipSubText;

    // Geometry & style metrics
    private final int panelOverlap;
    private final int innerCornerSize;
    private final int earPadding;
    private final boolean panelTextShadow;
    private final boolean buttonTextShadow;
    private final boolean buttonHoverTextShadow;
    private final boolean buttonPressedTextShadow;
    private final int buttonTextOffsetY;
    private final int buttonHoverOffsetY;
    private final int buttonPressedOffsetY;
    private final int slotHighlightOutset;
    private final int scrollbarTrackPadding;
    private final int scrollbarThumbWidth;
    private final int scrollbarThumbHeight;
    private final int inputPadding;
    private final int inactiveTabInset;
    private final boolean fluidShowUnit;
    private final boolean fluidFormatAmount;

    private UITheme(Builder b) {
        this.id = Objects.requireNonNull(b.id, "theme id must not be null");
        this.name = Objects.requireNonNull(b.name, "theme name must not be null");
        this.textures = Collections.unmodifiableMap(new LinkedHashMap<>(b.textures));
        this.tints = Collections.unmodifiableMap(new LinkedHashMap<>(b.tints));
        this.panelBg = b.panelBg;
        this.panelLight = b.panelLight;
        this.panelDark = b.panelDark;
        this.panelBorder = b.panelBorder;
        this.tabInactiveBg = b.tabInactiveBg;
        this.slotBg = b.slotBg;
        this.slotDark = b.slotDark;
        this.slotLight = b.slotLight;
        this.buttonBg = b.buttonBg;
        this.buttonHoverBg = b.buttonHoverBg;
        this.buttonSelectedBg = b.buttonSelectedBg;
        this.buttonDisabledBg = b.buttonDisabledBg;
        this.buttonText = b.buttonText;
        this.buttonHoverText = b.buttonHoverText != null ? b.buttonHoverText : b.buttonText;
        this.buttonPressedText = b.buttonPressedText != null ? b.buttonPressedText : this.buttonHoverText;
        this.buttonSelectedText = b.buttonSelectedText != null ? b.buttonSelectedText : b.buttonText;
        this.buttonDisabledText = b.buttonDisabledText;
        this.iconColor = b.iconColor != null ? b.iconColor : b.buttonText;
        this.iconDisabledColor = b.iconDisabledColor != null ? b.iconDisabledColor : b.buttonDisabledText;
        this.textPrimary = b.textPrimary;
        this.textSecondary = b.textSecondary;
        this.textMuted = b.textMuted;
        this.textAccent = b.textAccent;
        this.textSuccess = b.textSuccess;
        this.textWarning = b.textWarning;
        this.textDanger = b.textDanger;
        this.textOnDark = b.textOnDark;
        this.inputBg = b.inputBg;
        this.inputBorder = b.inputBorder;
        this.inputFocusBorder = b.inputFocusBorder;
        this.inputText = b.inputText;
        this.inputPlaceholder = b.inputPlaceholder;
        this.inputSelection = b.inputSelection;
        this.progressTrack = b.progressTrack;
        this.progressFill = b.progressFill;
        this.popoverBackdrop = b.popoverBackdrop;
        this.modalBackdrop = b.modalBackdrop;
        this.tooltipBg = b.tooltipBg;
        this.tooltipBorder = b.tooltipBorder;
        this.tooltipText = b.tooltipText;
        this.tooltipSubText = b.tooltipSubText;
        this.panelOverlap = b.panelOverlap;
        this.innerCornerSize = b.innerCornerSize;
        this.earPadding = b.earPadding;
        this.panelTextShadow = b.panelTextShadow;
        this.buttonTextShadow = b.buttonTextShadow;
        this.buttonHoverTextShadow = b.buttonHoverTextShadow != null ? b.buttonHoverTextShadow : b.buttonTextShadow;
        this.buttonPressedTextShadow = b.buttonPressedTextShadow != null ? b.buttonPressedTextShadow : this.buttonHoverTextShadow;
        this.buttonTextOffsetY = b.buttonTextOffsetY;
        this.buttonHoverOffsetY = b.buttonHoverOffsetY != null ? b.buttonHoverOffsetY : b.buttonTextOffsetY;
        this.buttonPressedOffsetY = b.buttonPressedOffsetY != null ? b.buttonPressedOffsetY : this.buttonHoverOffsetY;
        this.slotHighlightOutset = b.slotHighlightOutset;
        this.scrollbarTrackPadding = b.scrollbarTrackPadding;
        this.scrollbarThumbWidth = b.scrollbarThumbWidth;
        this.scrollbarThumbHeight = b.scrollbarThumbHeight;
        this.inputPadding = b.inputPadding;
        this.inactiveTabInset = b.inactiveTabInset;
        this.fluidShowUnit = b.fluidShowUnit;
        this.fluidFormatAmount = b.fluidFormatAmount;
    }

    /** Classic Minecraft light gray 3D bevel style with default procedural-generated textures. */
    public static final UITheme VANILLA = builder("vanilla", "Vanilla")
            .texture(ThemeSlot.PANEL, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "panel.png", 16, 16, 4))
            .texture(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "tab_inactive.png", 16, 16, 4))
            .texture(ThemeSlot.INNER_CORNER_TL, TextureSpec.full(VANILLA_TEX_ROOT + "inner_corner_tl.png", 4, 4))
            .texture(ThemeSlot.INNER_CORNER_TR, TextureSpec.full(VANILLA_TEX_ROOT + "inner_corner_tr.png", 4, 4))
            .texture(ThemeSlot.INNER_CORNER_BL, TextureSpec.full(VANILLA_TEX_ROOT + "inner_corner_bl.png", 4, 4))
            .texture(ThemeSlot.INNER_CORNER_BR, TextureSpec.full(VANILLA_TEX_ROOT + "inner_corner_br.png", 4, 4))
            .texture(ThemeSlot.SLOT, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "slot.png", 18, 18, 1))
            .texture(ThemeSlot.FLUID_SLOT, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "fluid_slot.png", 18, 18, 1))
            .texture(ThemeSlot.SLOT_HIGHLIGHT_BACK, TextureSpec.sprite("minecraft:container/slot_highlight_back"))
            .texture(ThemeSlot.SLOT_HIGHLIGHT_FRONT, TextureSpec.sprite("minecraft:container/slot_highlight_front"))
            .texture(ThemeSlot.BUTTON, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "button.png", 200, 20, 3))
            .texture(ThemeSlot.BUTTON_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "button_hover.png", 200, 20, 3))
            .texture(ThemeSlot.BUTTON_DISABLED, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "button_disabled.png", 200, 20, 3))
            .texture(ThemeSlot.ICON_BUTTON, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "icon_button.png", 16, 16, 2))
            .texture(ThemeSlot.ICON_BUTTON_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "icon_button_hover.png", 16, 16, 2))
            .texture(ThemeSlot.ICON_BUTTON_SELECTED, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "icon_button_selected.png", 16, 16, 2))
            .texture(ThemeSlot.ICON_BUTTON_SELECTED_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "icon_button_selected_hover.png", 16, 16, 2))
            .texture(ThemeSlot.ICON_BUTTON_DISABLED, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "icon_button_disabled.png", 16, 16, 2))
            .texture(ThemeSlot.INPUT, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "input.png", 18, 16, 2))
            .texture(ThemeSlot.INPUT_FOCUS, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "input_focus.png", 18, 16, 2))
            .texture(ThemeSlot.SCROLLBAR_TRACK, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "scrollbar_track.png", 12, 18, 1))
            .texture(ThemeSlot.SCROLLBAR_THUMB, TextureSpec.full(VANILLA_TEX_ROOT + "scrollbar_thumb.png", 12, 15))
            .texture(ThemeSlot.SCROLLBAR_THUMB_DISABLED, TextureSpec.full(VANILLA_TEX_ROOT + "scrollbar_thumb_disabled.png", 12, 15))
            .texture(ThemeSlot.PROGRESS_TRACK, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "progress_track.png", 20, 10, 1))
            .texture(ThemeSlot.PROGRESS_FILL, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "progress_fill.png", 18, 8, 1))
            .texture(ThemeSlot.SLIDER_TRACK, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "slider_track.png", 200, 20, 2))
            .texture(ThemeSlot.SLIDER_TRACK_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "slider_track_hover.png", 16, 16, 2))
            .texture(ThemeSlot.SLIDER_HANDLE, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "slider_handle.png", 8, 16, 2))
            .texture(ThemeSlot.SLIDER_HANDLE_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "slider_handle_hover.png", 8, 16, 2))
            .texture(ThemeSlot.CHECKBOX, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "checkbox.png", 16, 16, 2))
            .texture(ThemeSlot.CHECKBOX_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "checkbox_hover.png", 16, 16, 2))
            .texture(ThemeSlot.CHECKBOX_CHECKED, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "checkbox_checked.png", 16, 16, 2))
            .texture(ThemeSlot.CHECKBOX_CHECKED_HOVER, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "checkbox_checked_hover.png", 16, 16, 2))
            .texture(ThemeSlot.TOOLTIP, TextureSpec.nineSlice(VANILLA_TEX_ROOT + "tooltip.png", 16, 16, 2))
            .tint(ThemeSlot.PROGRESS_FILL, 0xFF39C5BB)
            .build();

    /** Modern dark slate theme derived from VANILLA textures via multiplicative tinting. */
    public static final UITheme DARK = builder("dark", "Dark")
            .parent(VANILLA)
            .tintPanelGroup(0xFF474E5B)
            .tint(ThemeSlot.TAB_INACTIVE, 0xFF393F4A)
            .tint(ThemeSlot.LEFT_TAB_INACTIVE, 0xFF393F4A)
            .tint(ThemeSlot.SLOT, 0xFF444A56)
            .tint(ThemeSlot.FLUID_SLOT, 0xFF444A56)
            .tint(ThemeSlot.SCROLLBAR_TRACK, 0xFF3F4550)
            .tint(ThemeSlot.SCROLLBAR_THUMB, 0xFFFFFFFF)
            .tint(ThemeSlot.SCROLLBAR_THUMB_DISABLED, 0xFFFFFFFF)
            .tint(ThemeSlot.BUTTON, 0xFF7A8599)
            .tint(ThemeSlot.BUTTON_HOVER, 0xFF909DB5)
            .tint(ThemeSlot.BUTTON_DISABLED, 0xFF555C69)
            .tint(ThemeSlot.ICON_BUTTON, 0xFF5D6575)
            .tint(ThemeSlot.ICON_BUTTON_HOVER, 0xFF707A8E)
            .tint(ThemeSlot.ICON_BUTTON_SELECTED, 0xFF4C8BB8)
            .tint(ThemeSlot.ICON_BUTTON_SELECTED_HOVER, 0xFF62A4D4)
            .tint(ThemeSlot.ICON_BUTTON_DISABLED, 0xFF424752)
            .tint(ThemeSlot.INPUT, 0xFF909BB0)
            .tint(ThemeSlot.INPUT_FOCUS, 0xFF66B2FF)
            .tint(ThemeSlot.PROGRESS_TRACK, 0xFF565E6E)
            .tint(ThemeSlot.PROGRESS_FILL, 0xFF39C5BB)
            .tint(ThemeSlot.SLIDER_TRACK, 0xFF444A56)
            .tint(ThemeSlot.SLIDER_TRACK_HOVER, 0xFF565E6E)
            .tint(ThemeSlot.SLIDER_HANDLE, 0xFF5D6575)
            .tint(ThemeSlot.SLIDER_HANDLE_HOVER, 0xFF707A8E)
            .tint(ThemeSlot.CHECKBOX, 0xFFE0E6F0)
            .tint(ThemeSlot.CHECKBOX_HOVER, 0xFFFFFFFF)
            .tint(ThemeSlot.CHECKBOX_CHECKED, 0xFF66B2FF)
            .tint(ThemeSlot.CHECKBOX_CHECKED_HOVER, 0xFF8CC8FF)
            .tint(ThemeSlot.TOOLTIP, 0xFF8CC8F0)
            .panelColors(0xFF2D3138, 0xFF484E59, 0xFF1A1D22, 0xFF0E1014, 0xFF22252B)
            .slotColors(0xFF1D2026, 0xFF111317, 0xFF3C424D)
            .buttonColors(0xFF3B404A, 0xFF4B5260, 0xFF2F5D7C, 0xFF272A30, 0xFFE8EDF5, 0xFF777E8A)
            .textColors(0xFFE2E6EE, 0xFF9AA3B2)
            .semanticTextColors(0xFF777E8A, 0xFF66B2FF, 0xFF5AE68A, 0xFFFFD166, 0xFFFF6B6B, 0xFFE6EEF4)
            .inputColors(0xFF14161A, 0xFF4B5260, 0xFF66B2FF, 0xFFF0F4FA, 0xFF6B7380)
            .progressColors(0xFF181B20, 0xFF39C5BB)
            .overlayColors(0x66000000, 0x99000000, 0xF212151C, 0xFF3D7EA6, 0xFFF2F6FC, 0xFFA2AEBF)
            .build();

    /** Crisp sharp-corner light industrial theme inspired by GTO / AE-UI LightMode (2px bottom lip + ice-blue hover + 1px press). */
    public static final UITheme MODERN = configureSharpTextures(builder("modern", "Modern"), MODERN_TEX_ROOT)
            .panelMetrics(2, 4, 4)
            .textShadows(false, false)
            .buttonHoverTextShadow(false)
            .buttonPressedTextShadow(false)
            .buttonTextOffsetY(-1)
            .buttonHoverOffsetY(-1)
            .buttonPressedOffsetY(0)
            .slotHighlightOutset(1)
            .scrollbarMetrics(1, 10, 15)
            .inputPadding(4)
            .inactiveTabInset(2)
            .panelColors(0xFFCBCCD4, 0xFFF2F2F2, 0xFF878FA5, 0xFF413F54, 0xFFA8ACBA)
            .slotColors(0xFFADB0C4, 0xFF9A9FB4, 0xFFF2F2F2)
            .buttonColors(0xFFC4C7D2, 0xFF9CD3FF, 0xFF4F8BC4, 0xFF696D88, 0xFF403E53, 0xFF3E4154)
            .buttonStateTextColors(0xFF1D2436, 0xFFFFFFFF)
            .iconColors(0xFF403E53, 0xFF3E4154)
            .textColors(0xFF403E53, 0xFF5A5E72)
            .semanticTextColors(0xFF74788E, 0xFF2368B8, 0xFF1F7A3E, 0xFFA86200, 0xFFC62828, 0xFFE6EEF4)
            .inputColors(0xFF1F222C, 0xFF6D7388, 0xFF4A9AE6, 0xFFEAF0F8, 0xFF7D8599)
            .inputSelection(0x883A86C8)
            .progressColors(0xFF878FA5, 0xFF3A86C8)
            .overlayColors(0x55000000, 0x88000000, 0xF21B1E28, 0xFF5BA9EB, 0xFFF2F6FC, 0xFFA8B4C8)
            .build();

    /** Crisp sharp-corner dark industrial theme inspired by GTO / AE-UI DarkMode (2px bottom lip + ice-blue hover + 1px press). */
    public static final UITheme MODERN_DARK = configureSharpTextures(builder("modern_dark", "Modern Dark"), MODERN_DARK_TEX_ROOT)
            .panelMetrics(2, 4, 4)
            .textShadows(false, true)
            .buttonHoverTextShadow(false)
            .buttonPressedTextShadow(false)
            .buttonTextOffsetY(-1)
            .buttonHoverOffsetY(-1)
            .buttonPressedOffsetY(0)
            .slotHighlightOutset(1)
            .scrollbarMetrics(1, 10, 15)
            .inputPadding(4)
            .inactiveTabInset(2)
            .panelColors(0xFF42434B, 0xFF8E8E8E, 0xFF1D2029, 0xFF0A090E, 0xFF2E3039)
            .slotColors(0xFF2D2F3C, 0xFF242631, 0xFF8E8E8E)
            .buttonColors(0xFF2B2E3B, 0xFF9CD3FF, 0xFF2C567A, 0xFF14151D, 0xFFECEEF5, 0xFF565A6B)
            .buttonStateTextColors(0xFF0A090E, 0xFFF2F8FF)
            .iconColors(0xFFDCE0EC, 0xFF565A6B)
            .textColors(0xFFE6E8F0, 0xFFA2A6B5)
            .semanticTextColors(0xFF74798A, 0xFF7EC4F8, 0xFF5AE68A, 0xFFFFD166, 0xFFFF6B6B, 0xFFE6EEF4)
            .inputColors(0xFF181A22, 0xFF6B6E7A, 0xFF9CD3FF, 0xFFF0F4FA, 0xFF74798A)
            .inputSelection(0x885DB4F5)
            .progressColors(0xFF14151D, 0xFF5DB4F5)
            .overlayColors(0x6606070B, 0x99050609, 0xF412141C, 0xFF7EC4F8, 0xFFF2F6FC, 0xFFA2A8B8)
            .build();

    /** Symmetric flat sharp-corner light industrial theme (same palette as {@link #MODERN}, without the 2px bottom lip). */
    public static final UITheme MODERN_CLEAN = configureCleanOverrides(
            builder("modern_clean", "Modern Clean").parent(MODERN),
            MODERN_CLEAN_TEX_ROOT
    )
            .panelMetrics(2, 4, 4)
            .buttonTextOffsetY(0)
            .buttonHoverOffsetY(0)
            .buttonPressedOffsetY(0)
            .build();

    /** Symmetric flat sharp-corner dark industrial theme (same palette as {@link #MODERN_DARK}, without the 2px bottom lip). */
    public static final UITheme MODERN_DARK_CLEAN = configureCleanOverrides(
            builder("modern_dark_clean", "Modern Dark Clean").parent(MODERN_DARK),
            MODERN_DARK_CLEAN_TEX_ROOT
    )
            .panelMetrics(2, 4, 4)
            .buttonTextOffsetY(0)
            .buttonHoverOffsetY(0)
            .buttonPressedOffsetY(0)
            .build();

    private static Builder configureCleanOverrides(Builder b, String root) {
        return b
                .texture(ThemeSlot.PANEL, TextureSpec.nineSlice(root + "panel.png", 16, 16, 2))
                .texture(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.nineSlice(root + "tab_inactive.png", 16, 16, 2))
                .texture(ThemeSlot.INNER_CORNER_TL, TextureSpec.full(root + "inner_corner_tl.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_TR, TextureSpec.full(root + "inner_corner_tr.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_BL, TextureSpec.full(root + "inner_corner_bl.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_BR, TextureSpec.full(root + "inner_corner_br.png", 4, 4))
                .texture(ThemeSlot.BUTTON, TextureSpec.nineSlice(root + "button.png", 32, 20, 2))
                .texture(ThemeSlot.BUTTON_HOVER, TextureSpec.nineSlice(root + "button_hover.png", 32, 20, 2))
                .texture(ThemeSlot.BUTTON_PRESSED, TextureSpec.nineSlice(root + "button_pressed.png", 32, 20, 2))
                .texture(ThemeSlot.BUTTON_SELECTED, TextureSpec.nineSlice(root + "button_selected.png", 32, 20, 2))
                .texture(ThemeSlot.BUTTON_SELECTED_HOVER, TextureSpec.nineSlice(root + "button_selected_hover.png", 32, 20, 2))
                .texture(ThemeSlot.ICON_BUTTON, TextureSpec.nineSlice(root + "icon_button.png", 16, 16, 2))
                .texture(ThemeSlot.ICON_BUTTON_HOVER, TextureSpec.nineSlice(root + "icon_button_hover.png", 16, 16, 2))
                .texture(ThemeSlot.ICON_BUTTON_PRESSED, TextureSpec.nineSlice(root + "icon_button_pressed.png", 16, 16, 2))
                .texture(ThemeSlot.ICON_BUTTON_SELECTED, TextureSpec.nineSlice(root + "icon_button_selected.png", 16, 16, 2))
                .texture(ThemeSlot.ICON_BUTTON_SELECTED_HOVER, TextureSpec.nineSlice(root + "icon_button_selected_hover.png", 16, 16, 2))
                .texture(ThemeSlot.TOGGLE_ON, TextureSpec.nineSlice(root + "toggle_on.png", 32, 20, 2))
                .texture(ThemeSlot.TOGGLE_ON_HOVER, TextureSpec.nineSlice(root + "toggle_on_hover.png", 32, 20, 2))
                .texture(ThemeSlot.ICON_TOGGLE_ON, TextureSpec.nineSlice(root + "icon_toggle_on.png", 16, 16, 2))
                .texture(ThemeSlot.ICON_TOGGLE_ON_HOVER, TextureSpec.nineSlice(root + "icon_toggle_on_hover.png", 16, 16, 2))
                .texture(ThemeSlot.SCROLLBAR_THUMB, TextureSpec.full(root + "scrollbar_thumb.png", 10, 15))
                .texture(ThemeSlot.SLIDER_HANDLE, TextureSpec.nineSlice(root + "slider_handle.png", 8, 16, 2))
                .texture(ThemeSlot.SLIDER_HANDLE_HOVER, TextureSpec.nineSlice(root + "slider_handle_hover.png", 8, 16, 2));
    }

    private static Builder configureSharpTextures(Builder b, String root) {
        return b
                .texture(ThemeSlot.PANEL, TextureSpec.nineSlice(root + "panel.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.nineSlice(root + "tab_inactive.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.INNER_CORNER_TL, TextureSpec.full(root + "inner_corner_tl.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_TR, TextureSpec.full(root + "inner_corner_tr.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_BL, TextureSpec.full(root + "inner_corner_bl.png", 4, 4))
                .texture(ThemeSlot.INNER_CORNER_BR, TextureSpec.full(root + "inner_corner_br.png", 4, 4))
                .texture(ThemeSlot.SLOT, TextureSpec.nineSlice(root + "slot.png", 18, 18, 1, 2, 1, 1))
                .texture(ThemeSlot.FLUID_SLOT, TextureSpec.nineSlice(root + "fluid_slot.png", 18, 18, 1, 2, 1, 1))
                .texture(ThemeSlot.SLOT_HIGHLIGHT_BACK, TextureSpec.nineSlice(root + "slot_highlight_back.png", 18, 18, 1))
                .texture(ThemeSlot.SLOT_HIGHLIGHT_FRONT, TextureSpec.nineSlice(root + "slot_highlight_front.png", 18, 18, 1))
                .texture(ThemeSlot.DRAG_TARGET_HIGHLIGHT, TextureSpec.nineSlice(root + "drag_target_highlight.png", 18, 18, 2))
                .texture(ThemeSlot.BUTTON, TextureSpec.nineSlice(root + "button.png", 32, 20, 2, 2, 2, 4))
                .texture(ThemeSlot.BUTTON_HOVER, TextureSpec.nineSlice(root + "button_hover.png", 32, 20, 2, 2, 2, 4))
                .texture(ThemeSlot.BUTTON_PRESSED, TextureSpec.nineSlice(root + "button_pressed.png", 32, 20, 2, 3, 2, 3))
                .texture(ThemeSlot.BUTTON_SELECTED, TextureSpec.nineSlice(root + "button_selected.png", 32, 20, 2, 2, 2, 4))
                .texture(ThemeSlot.BUTTON_SELECTED_HOVER, TextureSpec.nineSlice(root + "button_selected_hover.png", 32, 20, 2, 2, 2, 4))
                .texture(ThemeSlot.BUTTON_DISABLED, TextureSpec.nineSlice(root + "button_disabled.png", 32, 20, 2, 2, 2, 2))
                .texture(ThemeSlot.ICON_BUTTON, TextureSpec.nineSlice(root + "icon_button.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.ICON_BUTTON_HOVER, TextureSpec.nineSlice(root + "icon_button_hover.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.ICON_BUTTON_PRESSED, TextureSpec.nineSlice(root + "icon_button_pressed.png", 16, 16, 2, 3, 2, 3))
                .texture(ThemeSlot.ICON_BUTTON_SELECTED, TextureSpec.nineSlice(root + "icon_button_selected.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.ICON_BUTTON_SELECTED_HOVER, TextureSpec.nineSlice(root + "icon_button_selected_hover.png", 16, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.ICON_BUTTON_DISABLED, TextureSpec.nineSlice(root + "icon_button_disabled.png", 16, 16, 2, 2, 2, 2))
                .texture(ThemeSlot.TOGGLE_ON, TextureSpec.nineSlice(root + "toggle_on.png", 32, 20, 2, 3, 2, 3))
                .texture(ThemeSlot.TOGGLE_ON_HOVER, TextureSpec.nineSlice(root + "toggle_on_hover.png", 32, 20, 2, 3, 2, 3))
                .texture(ThemeSlot.ICON_TOGGLE_ON, TextureSpec.nineSlice(root + "icon_toggle_on.png", 16, 16, 2, 3, 2, 3))
                .texture(ThemeSlot.ICON_TOGGLE_ON_HOVER, TextureSpec.nineSlice(root + "icon_toggle_on_hover.png", 16, 16, 2, 3, 2, 3))
                .texture(ThemeSlot.INPUT, TextureSpec.nineSlice(root + "input.png", 18, 16, 1, 2, 1, 1))
                .texture(ThemeSlot.INPUT_FOCUS, TextureSpec.nineSlice(root + "input_focus.png", 18, 16, 1, 2, 1, 1))
                .texture(ThemeSlot.DISPLAY_PANEL, TextureSpec.nineSlice(root + "display_panel.png", 18, 18, 1, 3, 1, 1))
                .texture(ThemeSlot.INSET_PANEL, TextureSpec.nineSlice(root + "inset_panel.png", 16, 16, 1))
                .texture(ThemeSlot.DROPDOWN_OPTION_HOVER, TextureSpec.nineSlice(root + "dropdown_option_hover.png", 16, 12, 1))
                .texture(ThemeSlot.DROPDOWN_OPTION_SELECTED, TextureSpec.nineSlice(root + "dropdown_option_selected.png", 16, 12, 1))
                .texture(ThemeSlot.SCROLLBAR_TRACK, TextureSpec.nineSlice(root + "scrollbar_track.png", 12, 18, 1, 2, 1, 1))
                .texture(ThemeSlot.SCROLLBAR_THUMB, TextureSpec.full(root + "scrollbar_thumb.png", 10, 15))
                .texture(ThemeSlot.SCROLLBAR_THUMB_DISABLED, TextureSpec.full(root + "scrollbar_thumb_disabled.png", 10, 15))
                .texture(ThemeSlot.PROGRESS_TRACK, TextureSpec.nineSlice(root + "progress_track.png", 20, 10, 1, 2, 1, 1))
                .texture(ThemeSlot.PROGRESS_FILL, TextureSpec.nineSlice(root + "progress_fill.png", 18, 8, 1))
                .texture(ThemeSlot.SLIDER_TRACK, TextureSpec.nineSlice(root + "slider_track.png", 20, 16, 1, 2, 1, 1))
                .texture(ThemeSlot.SLIDER_TRACK_HOVER, TextureSpec.nineSlice(root + "slider_track_hover.png", 20, 16, 1, 2, 1, 1))
                .texture(ThemeSlot.SLIDER_HANDLE, TextureSpec.nineSlice(root + "slider_handle.png", 8, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.SLIDER_HANDLE_HOVER, TextureSpec.nineSlice(root + "slider_handle_hover.png", 8, 16, 2, 2, 2, 4))
                .texture(ThemeSlot.SLIDER_HANDLE_DISABLED, TextureSpec.nineSlice(root + "slider_handle_disabled.png", 8, 16, 2, 2, 2, 2))
                .texture(ThemeSlot.CHECKBOX, TextureSpec.full(root + "checkbox.png", 16, 16))
                .texture(ThemeSlot.CHECKBOX_HOVER, TextureSpec.full(root + "checkbox_hover.png", 16, 16))
                .texture(ThemeSlot.CHECKBOX_CHECKED, TextureSpec.full(root + "checkbox_checked.png", 16, 16))
                .texture(ThemeSlot.CHECKBOX_CHECKED_HOVER, TextureSpec.full(root + "checkbox_checked_hover.png", 16, 16))
                .texture(ThemeSlot.CHECKBOX_DISABLED, TextureSpec.full(root + "checkbox_disabled.png", 16, 16))
                .texture(ThemeSlot.TOOLTIP, TextureSpec.nineSlice(root + "tooltip.png", 16, 16, 2));
    }

    private static final Map<String, UITheme> REGISTRY = new LinkedHashMap<>();
    private static final State<UITheme> GLOBAL_THEME = State.of(MODERN_CLEAN);

    static {
        resetToBuiltins();
    }

    public static void resetToBuiltins() {
        REGISTRY.clear();
        REGISTRY.put(VANILLA.id(), VANILLA);
        REGISTRY.put(DARK.id(), DARK);
        REGISTRY.put(MODERN.id(), MODERN);
        REGISTRY.put(MODERN_DARK.id(), MODERN_DARK);
        REGISTRY.put(MODERN_CLEAN.id(), MODERN_CLEAN);
        REGISTRY.put(MODERN_DARK_CLEAN.id(), MODERN_DARK_CLEAN);
    }

    public static void register(UITheme theme) {
        Objects.requireNonNull(theme, "theme must not be null");
        REGISTRY.put(theme.id(), theme);
        UITheme active = GLOBAL_THEME.peek();
        if (active != null && active.id().equals(theme.id())) {
            GLOBAL_THEME.set(theme);
        }
    }

    public static UITheme get(String id) {
        return id != null ? REGISTRY.get(id) : null;
    }

    public static Map<String, UITheme> all() {
        return Collections.unmodifiableMap(REGISTRY);
    }

    public static State<UITheme> globalState() {
        return GLOBAL_THEME;
    }

    public static UITheme global() {
        return GLOBAL_THEME.get();
    }

    public static void setGlobal(UITheme theme) {
        GLOBAL_THEME.set(Objects.requireNonNull(theme, "theme must not be null"));
    }

    public static Builder builder(String id, String name) {
        return new Builder(id, name);
    }

    // --- Texture & Tint Queries ---

    public String id() { return id; }
    public String name() { return name; }

    public TextureSpec texture(String slotKey) {
        TextureSpec direct = textures.get(slotKey);
        if (direct != null) {
            return direct;
        }
        return deriveDirectionalTexture(slotKey);
    }

    private TextureSpec deriveDirectionalTexture(String slotKey) {
        if (slotKey == null) return null;
        return switch (slotKey) {
            case ThemeSlot.TAB_ACTIVE -> openFrom(ThemeSlot.PANEL, TextureSpec.OpenSide.BOTTOM);
            case ThemeSlot.BOTTOM_TAB_ACTIVE -> openFrom(ThemeSlot.PANEL, TextureSpec.OpenSide.TOP);
            case ThemeSlot.LEFT_TAB_ACTIVE, ThemeSlot.LEFT_EAR -> openFrom(ThemeSlot.PANEL, TextureSpec.OpenSide.RIGHT);
            case ThemeSlot.RIGHT_TAB_ACTIVE, ThemeSlot.SCROLL_EAR -> openFrom(ThemeSlot.PANEL, TextureSpec.OpenSide.LEFT);
            case ThemeSlot.TITLE_EAR, ThemeSlot.TAB_INACTIVE -> openFrom(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.OpenSide.BOTTOM);
            case ThemeSlot.BOTTOM_TAB_INACTIVE -> openFrom(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.OpenSide.TOP);
            case ThemeSlot.LEFT_TAB_INACTIVE -> openFrom(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.OpenSide.RIGHT);
            case ThemeSlot.RIGHT_TAB_INACTIVE -> openFrom(ThemeSlot.TAB_INACTIVE_PANEL, TextureSpec.OpenSide.LEFT);
            default -> null;
        };
    }

    private TextureSpec openFrom(String baseSlotKey, TextureSpec.OpenSide side) {
        TextureSpec base = textures.get(baseSlotKey);
        return base != null ? base.withOpenSide(side) : null;
    }

    public int tint(String slotKey) {
        Integer direct = tints.get(slotKey);
        if (direct != null) {
            return direct;
        }
        if (slotKey != null) {
            switch (slotKey) {
                case ThemeSlot.TAB_ACTIVE, ThemeSlot.BOTTOM_TAB_ACTIVE,
                     ThemeSlot.LEFT_TAB_ACTIVE, ThemeSlot.LEFT_EAR,
                     ThemeSlot.RIGHT_TAB_ACTIVE, ThemeSlot.SCROLL_EAR -> {
                    return tints.getOrDefault(ThemeSlot.PANEL, 0xFFFFFFFF);
                }
                case ThemeSlot.TITLE_EAR, ThemeSlot.TAB_INACTIVE, ThemeSlot.BOTTOM_TAB_INACTIVE,
                     ThemeSlot.LEFT_TAB_INACTIVE, ThemeSlot.RIGHT_TAB_INACTIVE -> {
                    Integer tabTint = tints.get(ThemeSlot.TAB_INACTIVE);
                    return tabTint != null ? tabTint : tints.getOrDefault(ThemeSlot.TAB_INACTIVE_PANEL, 0xFFFFFFFF);
                }
                default -> {}
            }
        }
        return 0xFFFFFFFF;
    }

    public Map<String, TextureSpec> textures() { return textures; }
    public Map<String, Integer> tints() { return tints; }

    // --- Semantic Palette Accessors (also used as procedural fallback) ---

    public int panelBg() { return panelBg; }
    public int panelLight() { return panelLight; }
    public int panelDark() { return panelDark; }
    public int panelBorder() { return panelBorder; }
    public int tabInactiveBg() { return tabInactiveBg; }
    public int slotBg() { return slotBg; }
    public int slotDark() { return slotDark; }
    public int slotLight() { return slotLight; }
    public int buttonBg() { return buttonBg; }
    public int buttonHoverBg() { return buttonHoverBg; }
    public int buttonSelectedBg() { return buttonSelectedBg; }
    public int buttonDisabledBg() { return buttonDisabledBg; }
    public int buttonText() { return buttonText; }
    public int buttonHoverText() { return buttonHoverText; }
    public int buttonPressedText() { return buttonPressedText; }
    public int buttonSelectedText() { return buttonSelectedText; }
    public int buttonDisabledText() { return buttonDisabledText; }
    public int iconColor() { return iconColor; }
    public int iconDisabledColor() { return iconDisabledColor; }
    public int textPrimary() { return textPrimary; }
    public int textSecondary() { return textSecondary; }
    public int textMuted() { return textMuted; }
    public int textAccent() { return textAccent; }
    public int textSuccess() { return textSuccess; }
    public int textWarning() { return textWarning; }
    public int textDanger() { return textDanger; }
    public int textOnDark() { return textOnDark; }

    /** Resolves a semantic {@link ThemeTextColor} role to its concrete ARGB value in this theme. */
    public int textColor(ThemeTextColor role) {
        if (role == null) return textPrimary;
        return switch (role) {
            case PRIMARY -> textPrimary;
            case SECONDARY -> textSecondary;
            case MUTED -> textMuted;
            case ACCENT -> textAccent;
            case SUCCESS -> textSuccess;
            case WARNING -> textWarning;
            case DANGER -> textDanger;
            case ON_ACCENT -> buttonSelectedText;
            case ON_DARK -> textOnDark;
        };
    }
    public int inputBg() { return inputBg; }
    public int inputBorder() { return inputBorder; }
    public int inputFocusBorder() { return inputFocusBorder; }
    public int inputText() { return inputText; }
    public int inputPlaceholder() { return inputPlaceholder; }
    public int inputSelection() { return inputSelection; }
    public int progressTrack() { return progressTrack; }
    public int progressFill() { return progressFill; }
    public int popoverBackdrop() { return popoverBackdrop; }
    public int modalBackdrop() { return modalBackdrop; }
    public int tooltipBg() { return tooltipBg; }
    public int tooltipBorder() { return tooltipBorder; }
    public int tooltipText() { return tooltipText; }
    public int tooltipSubText() { return tooltipSubText; }

    // --- Geometry & Style Metrics ---

    public int panelOverlap() { return panelOverlap; }
    public int innerCornerSize() { return innerCornerSize; }
    public int earPadding() { return earPadding; }
    public boolean panelTextShadow() { return panelTextShadow; }
    public boolean buttonTextShadow() { return buttonTextShadow; }
    public boolean buttonHoverTextShadow() { return buttonHoverTextShadow; }
    public boolean buttonPressedTextShadow() { return buttonPressedTextShadow; }
    public int buttonTextOffsetY() { return buttonTextOffsetY; }
    public int buttonHoverOffsetY() { return buttonHoverOffsetY; }
    public int buttonPressedOffsetY() { return buttonPressedOffsetY; }
    public int slotHighlightOutset() { return slotHighlightOutset; }
    public int scrollbarTrackPadding() { return scrollbarTrackPadding; }
    public int scrollbarThumbWidth() { return scrollbarThumbWidth; }
    public int scrollbarThumbHeight() { return scrollbarThumbHeight; }
    public int inputPadding() { return inputPadding; }
    public int inactiveTabInset() { return inactiveTabInset; }
    public boolean fluidShowUnit() { return fluidShowUnit; }
    public boolean fluidFormatAmount() { return fluidFormatAmount; }

    public static final class Builder {
        private final String id;
        private String name;
        private final Map<String, TextureSpec> textures = new LinkedHashMap<>();
        private final Map<String, Integer> tints = new LinkedHashMap<>();

        private int panelBg = 0xFFC6C6C6;
        private int panelLight = 0xFFFFFFFF;
        private int panelDark = 0xFF555555;
        private int panelBorder = 0xFF000000;
        private int tabInactiveBg = 0xFF9E9E9E;
        private int slotBg = 0xFF8B8B8B;
        private int slotDark = 0xFF373737;
        private int slotLight = 0xFFFFFFFF;
        private int buttonBg = 0xFF8B8B8B;
        private int buttonHoverBg = 0xFFA0A0A0;
        private int buttonSelectedBg = 0xFF6E7F91;
        private int buttonDisabledBg = 0xFF5A5A5A;
        private int buttonText = 0xFFFFFFFF;
        private Integer buttonHoverText = null;
        private Integer buttonPressedText = null;
        private Integer buttonSelectedText = null;
        private int buttonDisabledText = 0xFFA0A0A0;
        private Integer iconColor = null;
        private Integer iconDisabledColor = null;
        private int textPrimary = 0xFF404040;
        private int textSecondary = 0xFF606060;
        private int textMuted = 0xFF787878;
        private int textAccent = 0xFF1D5FA8;
        private int textSuccess = 0xFF1F7A3E;
        private int textWarning = 0xFFA86200;
        private int textDanger = 0xFFC62828;
        private int textOnDark = 0xFFE6EEF4;
        private int inputBg = 0xFF000000;
        private int inputBorder = 0xFFA0A0A0;
        private int inputFocusBorder = 0xFFFFFFFF;
        private int inputText = 0xFFE0E0E0;
        private int inputPlaceholder = 0xFF707070;
        private int inputSelection = 0x802F72A8;
        private int progressTrack = 0xFF373737;
        private int progressFill = 0xFF39C5BB;
        private int popoverBackdrop = 0x55000000;
        private int modalBackdrop = 0x88000000;
        private int tooltipBg = 0xF0100010;
        private int tooltipBorder = 0x505000FF;
        private int tooltipText = 0xFFFFFFFF;
        private int tooltipSubText = 0xFFAAAAAA;

        private int panelOverlap = 3;
        private int innerCornerSize = 4;
        private int earPadding = 4;
        private boolean panelTextShadow = false;
        private boolean buttonTextShadow = true;
        private Boolean buttonHoverTextShadow = null;
        private Boolean buttonPressedTextShadow = null;
        private int buttonTextOffsetY = 0;
        private Integer buttonHoverOffsetY = null;
        private Integer buttonPressedOffsetY = null;
        private int slotHighlightOutset = 4;
        private int scrollbarTrackPadding = 1;
        private int scrollbarThumbWidth = 12;
        private int scrollbarThumbHeight = 15;
        private int inputPadding = 4;
        private int inactiveTabInset = 0;
        private boolean fluidShowUnit = false;
        private boolean fluidFormatAmount = true;

        private Builder(String id, String name) {
            this.id = Objects.requireNonNull(id);
            this.name = Objects.requireNonNull(name);
        }

        public Builder name(String name) {
            this.name = Objects.requireNonNull(name);
            return this;
        }

        /** Copies all textures, tints, and palette colors from a parent theme. */
        public Builder parent(UITheme parent) {
            if (parent == null) return this;
            this.textures.clear();
            this.textures.putAll(parent.textures);
            this.tints.clear();
            this.tints.putAll(parent.tints);
            this.panelBg = parent.panelBg;
            this.panelLight = parent.panelLight;
            this.panelDark = parent.panelDark;
            this.panelBorder = parent.panelBorder;
            this.tabInactiveBg = parent.tabInactiveBg;
            this.slotBg = parent.slotBg;
            this.slotDark = parent.slotDark;
            this.slotLight = parent.slotLight;
            this.buttonBg = parent.buttonBg;
            this.buttonHoverBg = parent.buttonHoverBg;
            this.buttonSelectedBg = parent.buttonSelectedBg;
            this.buttonDisabledBg = parent.buttonDisabledBg;
            this.buttonText = parent.buttonText;
            this.buttonHoverText = parent.buttonHoverText == parent.buttonText ? null : parent.buttonHoverText;
            this.buttonPressedText = parent.buttonPressedText == parent.buttonHoverText ? null : parent.buttonPressedText;
            this.buttonSelectedText = parent.buttonSelectedText == parent.buttonText ? null : parent.buttonSelectedText;
            this.buttonDisabledText = parent.buttonDisabledText;
            this.iconColor = parent.iconColor == parent.buttonText ? null : parent.iconColor;
            this.iconDisabledColor = parent.iconDisabledColor == parent.buttonDisabledText ? null : parent.iconDisabledColor;
            this.textPrimary = parent.textPrimary;
            this.textSecondary = parent.textSecondary;
            this.textMuted = parent.textMuted;
            this.textAccent = parent.textAccent;
            this.textSuccess = parent.textSuccess;
            this.textWarning = parent.textWarning;
            this.textDanger = parent.textDanger;
            this.textOnDark = parent.textOnDark;
            this.inputBg = parent.inputBg;
            this.inputBorder = parent.inputBorder;
            this.inputFocusBorder = parent.inputFocusBorder;
            this.inputText = parent.inputText;
            this.inputPlaceholder = parent.inputPlaceholder;
            this.inputSelection = parent.inputSelection;
            this.progressTrack = parent.progressTrack;
            this.progressFill = parent.progressFill;
            this.popoverBackdrop = parent.popoverBackdrop;
            this.modalBackdrop = parent.modalBackdrop;
            this.tooltipBg = parent.tooltipBg;
            this.tooltipBorder = parent.tooltipBorder;
            this.tooltipText = parent.tooltipText;
            this.tooltipSubText = parent.tooltipSubText;
            this.panelOverlap = parent.panelOverlap;
            this.innerCornerSize = parent.innerCornerSize;
            this.earPadding = parent.earPadding;
            this.panelTextShadow = parent.panelTextShadow;
            this.buttonTextShadow = parent.buttonTextShadow;
            this.buttonHoverTextShadow = parent.buttonHoverTextShadow == parent.buttonTextShadow ? null : parent.buttonHoverTextShadow;
            this.buttonPressedTextShadow = parent.buttonPressedTextShadow == parent.buttonHoverTextShadow ? null : parent.buttonPressedTextShadow;
            this.buttonTextOffsetY = parent.buttonTextOffsetY;
            this.buttonHoverOffsetY = parent.buttonHoverOffsetY == parent.buttonTextOffsetY ? null : parent.buttonHoverOffsetY;
            this.buttonPressedOffsetY = parent.buttonPressedOffsetY == parent.buttonHoverOffsetY ? null : parent.buttonPressedOffsetY;
            this.slotHighlightOutset = parent.slotHighlightOutset;
            this.scrollbarTrackPadding = parent.scrollbarTrackPadding;
            this.scrollbarThumbWidth = parent.scrollbarThumbWidth;
            this.scrollbarThumbHeight = parent.scrollbarThumbHeight;
            this.inputPadding = parent.inputPadding;
            this.inactiveTabInset = parent.inactiveTabInset;
            this.fluidShowUnit = parent.fluidShowUnit;
            this.fluidFormatAmount = parent.fluidFormatAmount;
            return this;
        }

        public Builder texture(String slotKey, TextureSpec spec) {
            if (spec == null) {
                this.textures.remove(slotKey);
            } else {
                this.textures.put(slotKey, spec);
            }
            return this;
        }

        public Builder sprite(String slotKey, String spriteId) {
            return texture(slotKey, TextureSpec.sprite(spriteId));
        }

        public Builder fullTexture(String slotKey, String resourceId, int width, int height) {
            return texture(slotKey, TextureSpec.full(resourceId, width, height));
        }

        public Builder uvTexture(String slotKey, String resourceId, int texW, int texH, int u, int v, int uW, int vH) {
            return texture(slotKey, TextureSpec.uv(resourceId, texW, texH, u, v, uW, vH));
        }

        public Builder nineSlice(String slotKey, String resourceId, int width, int height, int border) {
            return texture(slotKey, TextureSpec.nineSlice(resourceId, width, height, border));
        }

        public Builder nineSlice(
                String slotKey, String resourceId, int width, int height,
                int borderLeft, int borderTop, int borderRight, int borderBottom
        ) {
            return texture(slotKey, TextureSpec.nineSlice(resourceId, width, height, borderLeft, borderTop, borderRight, borderBottom));
        }

        /**
         * Configures multiple theme slots from a shared spritesheet / texture atlas without repeating
         * the atlas resource ID and dimensions.
         */
        public Builder atlas(String atlasResourceId, int atlasWidth, int atlasHeight, Consumer<AtlasScope> configurator) {
            Objects.requireNonNull(atlasResourceId, "atlasResourceId must not be null");
            Objects.requireNonNull(configurator, "configurator must not be null");
            configurator.accept(new AtlasScope(this, atlasResourceId, atlasWidth, atlasHeight));
            return this;
        }

        /**
         * Rewrites the resource path prefix of all currently configured non-sprite textures
         * (e.g. from {@code "etlib:textures/gui/theme/"} to {@code "mymod:textures/gui/theme/"}).
         */
        public Builder rebindTextures(String fromPrefix, String toPrefix) {
            Objects.requireNonNull(fromPrefix, "fromPrefix must not be null");
            Objects.requireNonNull(toPrefix, "toPrefix must not be null");
            for (Map.Entry<String, TextureSpec> entry : this.textures.entrySet()) {
                TextureSpec spec = entry.getValue();
                if (spec != null && spec.mode() != TextureSpec.Mode.SPRITE && spec.resourceId().startsWith(fromPrefix)) {
                    String nextId = toPrefix + spec.resourceId().substring(fromPrefix.length());
                    entry.setValue(withResourceId(spec, nextId));
                }
            }
            return this;
        }

        /**
         * Replaces the texture resource ID of all non-sprite textures (useful when reskinning an atlas-based parent theme).
         */
        public Builder rebindAtlas(String newAtlasResourceId) {
            Objects.requireNonNull(newAtlasResourceId, "newAtlasResourceId must not be null");
            for (Map.Entry<String, TextureSpec> entry : this.textures.entrySet()) {
                TextureSpec spec = entry.getValue();
                if (spec != null && spec.mode() != TextureSpec.Mode.SPRITE) {
                    entry.setValue(withResourceId(spec, newAtlasResourceId));
                }
            }
            return this;
        }

        private static TextureSpec withResourceId(TextureSpec spec, String resourceId) {
            return new TextureSpec(
                    spec.mode(), resourceId,
                    spec.textureWidth(), spec.textureHeight(),
                    spec.u(), spec.v(), spec.uWidth(), spec.vHeight(),
                    spec.borderLeft(), spec.borderTop(), spec.borderRight(), spec.borderBottom(),
                    spec.tiled()
            );
        }

        public Builder clearTextures() {
            this.textures.clear();
            return this;
        }

        public Builder tint(String slotKey, int argb) {
            this.tints.put(slotKey, argb);
            return this;
        }

        /** Applies one unified tint across panel, ears, active tabs, and all 4 inner corner patches. */
        public Builder tintPanelGroup(int argb) {
            tint(ThemeSlot.PANEL, argb);
            tint(ThemeSlot.TAB_ACTIVE, argb);
            tint(ThemeSlot.BOTTOM_TAB_ACTIVE, argb);
            tint(ThemeSlot.LEFT_TAB_ACTIVE, argb);
            tint(ThemeSlot.LEFT_EAR, argb);
            tint(ThemeSlot.RIGHT_TAB_ACTIVE, argb);
            tint(ThemeSlot.SCROLL_EAR, argb);
            tint(ThemeSlot.INNER_CORNER_TL, argb);
            tint(ThemeSlot.INNER_CORNER_TR, argb);
            tint(ThemeSlot.INNER_CORNER_BL, argb);
            tint(ThemeSlot.INNER_CORNER_BR, argb);
            return this;
        }

        public Builder panelColors(int bg, int light, int dark, int border, int tabInactiveBg) {
            this.panelBg = bg;
            this.panelLight = light;
            this.panelDark = dark;
            this.panelBorder = border;
            this.tabInactiveBg = tabInactiveBg;
            return this;
        }

        public Builder slotColors(int bg, int dark, int light) {
            this.slotBg = bg;
            this.slotDark = dark;
            this.slotLight = light;
            return this;
        }

        public Builder buttonColors(int bg, int hover, int selected, int disabled, int text, int disabledText) {
            this.buttonBg = bg;
            this.buttonHoverBg = hover;
            this.buttonSelectedBg = selected;
            this.buttonDisabledBg = disabled;
            this.buttonText = text;
            this.buttonDisabledText = disabledText;
            return this;
        }

        public Builder buttonHoverText(int argb) {
            this.buttonHoverText = argb;
            return this;
        }

        public Builder buttonPressedText(int argb) {
            this.buttonPressedText = argb;
            return this;
        }

        public Builder buttonSelectedText(int argb) {
            this.buttonSelectedText = argb;
            return this;
        }

        public Builder buttonStateTextColors(int hoverText, int selectedText) {
            this.buttonHoverText = hoverText;
            this.buttonSelectedText = selectedText;
            return this;
        }

        public Builder iconColor(int argb) {
            this.iconColor = argb;
            return this;
        }

        public Builder iconDisabledColor(int argb) {
            this.iconDisabledColor = argb;
            return this;
        }

        public Builder iconColors(int normal, int disabled) {
            this.iconColor = normal;
            this.iconDisabledColor = disabled;
            return this;
        }

        public Builder textColors(int primary, int secondary) {
            this.textPrimary = primary;
            this.textSecondary = secondary;
            return this;
        }

        public Builder semanticTextColors(int muted, int accent, int success, int warning, int danger, int onDark) {
            this.textMuted = muted;
            this.textAccent = accent;
            this.textSuccess = success;
            this.textWarning = warning;
            this.textDanger = danger;
            this.textOnDark = onDark;
            return this;
        }

        public Builder textMuted(int argb) { this.textMuted = argb; return this; }
        public Builder textAccent(int argb) { this.textAccent = argb; return this; }
        public Builder textSuccess(int argb) { this.textSuccess = argb; return this; }
        public Builder textWarning(int argb) { this.textWarning = argb; return this; }
        public Builder textDanger(int argb) { this.textDanger = argb; return this; }
        public Builder textOnDark(int argb) { this.textOnDark = argb; return this; }

        public Builder inputColors(int bg, int border, int focusBorder, int text, int placeholder) {
            this.inputBg = bg;
            this.inputBorder = border;
            this.inputFocusBorder = focusBorder;
            this.inputText = text;
            this.inputPlaceholder = placeholder;
            return this;
        }

        public Builder inputSelection(int argb) {
            this.inputSelection = argb;
            return this;
        }

        public Builder progressColors(int track, int fill) {
            this.progressTrack = track;
            this.progressFill = fill;
            return this;
        }

        public Builder overlayColors(int popoverBackdrop, int modalBackdrop, int tooltipBg, int tooltipBorder, int tooltipText, int tooltipSubText) {
            this.popoverBackdrop = popoverBackdrop;
            this.modalBackdrop = modalBackdrop;
            this.tooltipBg = tooltipBg;
            this.tooltipBorder = tooltipBorder;
            this.tooltipText = tooltipText;
            this.tooltipSubText = tooltipSubText;
            return this;
        }

        public Builder colorByName(String key, int argb) {
            switch (key) {
                case "panelBg" -> this.panelBg = argb;
                case "panelLight" -> this.panelLight = argb;
                case "panelDark" -> this.panelDark = argb;
                case "panelBorder" -> this.panelBorder = argb;
                case "tabInactiveBg" -> this.tabInactiveBg = argb;
                case "slotBg" -> this.slotBg = argb;
                case "slotDark" -> this.slotDark = argb;
                case "slotLight" -> this.slotLight = argb;
                case "buttonBg" -> this.buttonBg = argb;
                case "buttonHoverBg" -> this.buttonHoverBg = argb;
                case "buttonSelectedBg" -> this.buttonSelectedBg = argb;
                case "buttonDisabledBg" -> this.buttonDisabledBg = argb;
                case "buttonText" -> this.buttonText = argb;
                case "buttonHoverText" -> this.buttonHoverText = argb;
                case "buttonPressedText" -> this.buttonPressedText = argb;
                case "buttonSelectedText" -> this.buttonSelectedText = argb;
                case "buttonDisabledText" -> this.buttonDisabledText = argb;
                case "iconColor" -> this.iconColor = argb;
                case "iconDisabledColor" -> this.iconDisabledColor = argb;
                case "textPrimary" -> this.textPrimary = argb;
                case "textSecondary" -> this.textSecondary = argb;
                case "textMuted" -> this.textMuted = argb;
                case "textAccent" -> this.textAccent = argb;
                case "textSuccess" -> this.textSuccess = argb;
                case "textWarning" -> this.textWarning = argb;
                case "textDanger" -> this.textDanger = argb;
                case "textOnDark" -> this.textOnDark = argb;
                case "inputBg" -> this.inputBg = argb;
                case "inputBorder" -> this.inputBorder = argb;
                case "inputFocusBorder" -> this.inputFocusBorder = argb;
                case "inputText" -> this.inputText = argb;
                case "inputPlaceholder" -> this.inputPlaceholder = argb;
                case "inputSelection" -> this.inputSelection = argb;
                case "progressTrack" -> this.progressTrack = argb;
                case "progressFill" -> this.progressFill = argb;
                case "popoverBackdrop" -> this.popoverBackdrop = argb;
                case "modalBackdrop" -> this.modalBackdrop = argb;
                case "tooltipBg" -> this.tooltipBg = argb;
                case "tooltipBorder" -> this.tooltipBorder = argb;
                case "tooltipText" -> this.tooltipText = argb;
                case "tooltipSubText" -> this.tooltipSubText = argb;
                default -> {}
            }
            return this;
        }

        public Builder panelOverlap(int panelOverlap) {
            this.panelOverlap = Math.max(0, panelOverlap);
            return this;
        }

        public Builder innerCornerSize(int innerCornerSize) {
            this.innerCornerSize = Math.max(0, innerCornerSize);
            return this;
        }

        public Builder earPadding(int earPadding) {
            this.earPadding = Math.max(0, earPadding);
            return this;
        }

        public Builder panelMetrics(int panelOverlap, int innerCornerSize, int earPadding) {
            return panelOverlap(panelOverlap).innerCornerSize(innerCornerSize).earPadding(earPadding);
        }

        public Builder panelTextShadow(boolean panelTextShadow) {
            this.panelTextShadow = panelTextShadow;
            return this;
        }

        public Builder buttonTextShadow(boolean buttonTextShadow) {
            this.buttonTextShadow = buttonTextShadow;
            return this;
        }

        public Builder buttonHoverTextShadow(boolean buttonHoverTextShadow) {
            this.buttonHoverTextShadow = buttonHoverTextShadow;
            return this;
        }

        public Builder buttonPressedTextShadow(boolean buttonPressedTextShadow) {
            this.buttonPressedTextShadow = buttonPressedTextShadow;
            return this;
        }

        public Builder buttonTextOffsetY(int buttonTextOffsetY) {
            this.buttonTextOffsetY = buttonTextOffsetY;
            return this;
        }

        public Builder buttonHoverOffsetY(int buttonHoverOffsetY) {
            this.buttonHoverOffsetY = buttonHoverOffsetY;
            return this;
        }

        public Builder buttonPressedOffsetY(int buttonPressedOffsetY) {
            this.buttonPressedOffsetY = buttonPressedOffsetY;
            return this;
        }

        public Builder textShadows(boolean panelTextShadow, boolean buttonTextShadow) {
            this.panelTextShadow = panelTextShadow;
            this.buttonTextShadow = buttonTextShadow;
            return this;
        }

        public Builder slotHighlightOutset(int slotHighlightOutset) {
            this.slotHighlightOutset = Math.max(0, slotHighlightOutset);
            return this;
        }

        public Builder scrollbarTrackPadding(int scrollbarTrackPadding) {
            this.scrollbarTrackPadding = Math.max(0, scrollbarTrackPadding);
            return this;
        }

        public Builder scrollbarThumbSize(int width, int height) {
            this.scrollbarThumbWidth = Math.max(1, width);
            this.scrollbarThumbHeight = Math.max(4, height);
            return this;
        }

        public Builder scrollbarMetrics(int trackPadding, int thumbWidth, int thumbHeight) {
            return scrollbarTrackPadding(trackPadding).scrollbarThumbSize(thumbWidth, thumbHeight);
        }

        public Builder inputPadding(int inputPadding) {
            this.inputPadding = Math.max(0, inputPadding);
            return this;
        }

        /** Shrinks inactive tabs inward from their outer edge by this many pixels (e.g. 2 for vanilla-style shorter unselected tabs). */
        public Builder inactiveTabInset(int inactiveTabInset) {
            this.inactiveTabInset = Math.max(0, inactiveTabInset);
            return this;
        }

        /** Default whether {@link xyz.eaker.etlib.ui.widget.FluidSlotWidget} appends the {@code mB} unit suffix. */
        public Builder fluidShowUnit(boolean fluidShowUnit) {
            this.fluidShowUnit = fluidShowUnit;
            return this;
        }

        /** Default whether {@link xyz.eaker.etlib.ui.widget.FluidSlotWidget} compacts large mB amounts (K/M/G/T...). */
        public Builder fluidFormatAmount(boolean fluidFormatAmount) {
            this.fluidFormatAmount = fluidFormatAmount;
            return this;
        }

        public Builder fluidAmountDisplay(boolean showUnit, boolean formatAmount) {
            this.fluidShowUnit = showUnit;
            this.fluidFormatAmount = formatAmount;
            return this;
        }

        public Builder metricByName(String key, int value) {
            if (key == null) return this;
            switch (key) {
                case "panelOverlap" -> panelOverlap(value);
                case "innerCornerSize" -> innerCornerSize(value);
                case "earPadding" -> earPadding(value);
                case "slotHighlightOutset" -> slotHighlightOutset(value);
                case "scrollbarTrackPadding" -> scrollbarTrackPadding(value);
                case "scrollbarThumbWidth" -> this.scrollbarThumbWidth = Math.max(1, value);
                case "scrollbarThumbHeight" -> this.scrollbarThumbHeight = Math.max(4, value);
                case "inputPadding" -> inputPadding(value);
                case "inactiveTabInset" -> inactiveTabInset(value);
                case "buttonTextOffsetY" -> buttonTextOffsetY(value);
                case "buttonHoverOffsetY" -> buttonHoverOffsetY(value);
                case "buttonPressedOffsetY" -> buttonPressedOffsetY(value);
                default -> {}
            }
            return this;
        }

        public Builder flagByName(String key, boolean value) {
            if (key == null) return this;
            switch (key) {
                case "panelTextShadow" -> panelTextShadow(value);
                case "buttonTextShadow" -> buttonTextShadow(value);
                case "buttonHoverTextShadow" -> buttonHoverTextShadow(value);
                case "buttonPressedTextShadow" -> buttonPressedTextShadow(value);
                case "fluidShowUnit" -> fluidShowUnit(value);
                case "fluidFormatAmount" -> fluidFormatAmount(value);
                default -> {}
            }
            return this;
        }

        public UITheme build() {
            return new UITheme(this);
        }

        /** Builds and immediately registers this theme in {@link UITheme#register(UITheme)}. */
        public UITheme buildAndRegister() {
            UITheme theme = build();
            UITheme.register(theme);
            return theme;
        }
    }

    /**
     * Scoped helper passed to {@link Builder#atlas(String, int, int, Consumer)} for declaring
     * UV and 9-slice regions from a single spritesheet.
     */
    public static final class AtlasScope {
        private final Builder builder;
        private final String atlasId;
        private final int atlasW;
        private final int atlasH;

        private AtlasScope(Builder builder, String atlasId, int atlasW, int atlasH) {
            this.builder = builder;
            this.atlasId = atlasId;
            this.atlasW = atlasW;
            this.atlasH = atlasH;
        }

        public AtlasScope uv(String slotKey, int u, int v, int uW, int vH) {
            builder.texture(slotKey, TextureSpec.uv(atlasId, atlasW, atlasH, u, v, uW, vH));
            return this;
        }

        public AtlasScope nineSlice(String slotKey, int u, int v, int uW, int vH, int border) {
            return nineSlice(slotKey, u, v, uW, vH, border, border, border, border);
        }

        public AtlasScope nineSlice(
                String slotKey, int u, int v, int uW, int vH,
                int borderLeft, int borderTop, int borderRight, int borderBottom
        ) {
            builder.texture(slotKey, TextureSpec.nineSlice(
                    atlasId, atlasW, atlasH, u, v, uW, vH,
                    borderLeft, borderTop, borderRight, borderBottom, false
            ));
            return this;
        }

        public AtlasScope nineSliceTiled(
                String slotKey, int u, int v, int uW, int vH,
                int borderLeft, int borderTop, int borderRight, int borderBottom
        ) {
            builder.texture(slotKey, TextureSpec.nineSlice(
                    atlasId, atlasW, atlasH, u, v, uW, vH,
                    borderLeft, borderTop, borderRight, borderBottom, true
            ));
            return this;
        }
    }
}
