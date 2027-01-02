package xyz.eaker.etlib.api.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import xyz.eaker.etlib.ui.core.Align;
import xyz.eaker.etlib.ui.core.State;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.render.ETThemeOverrides;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.BuiltinTheme;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.DisabledStyle;
import xyz.eaker.etlib.ui.render.ETThemeOverrides.TriState;
import xyz.eaker.etlib.ui.render.IDrawable;
import xyz.eaker.etlib.ui.widget.DynamicTabController;
import xyz.eaker.etlib.ui.widget.TabEntry;

import java.util.List;

/**
 * Built-in interactive ETLib theme configuration and live-preview screen, registered via
 * NeoForge's {@code IConfigScreenFactory} so users can switch between built-in/resource-pack
 * themes and tweak appearance overrides directly in-game.
 */
public class ETThemeConfigScreen extends ETScreen {

    private static final List<BuiltinTheme> BUILTIN_THEMES = List.of(BuiltinTheme.values());

    private static final List<TriState> TRI_STATES = List.of(
            TriState.THEME_DEFAULT,
            TriState.ENABLED,
            TriState.DISABLED
    );

    private static final List<DisabledStyle> DISABLED_STYLES = List.of(
            DisabledStyle.THEME_DEFAULT,
            DisabledStyle.SOLID,
            DisabledStyle.HATCHED
    );

    private final Screen parentScreen;

    private State<Boolean> useCustomThemeState;
    private State<BuiltinTheme> builtinThemeState;
    private State<String> customThemeIdState;
    private State<String> panelTintState;
    private State<String> progressTintState;
    private State<TriState> fluidShowUnitState;
    private State<TriState> fluidFormatAmountState;
    private State<TriState> panelTextShadowState;
    private State<TriState> buttonTextShadowState;
    private State<Integer> inactiveTabInsetState;
    private State<DisabledStyle> disabledStyleState;

    private final State<Boolean> previewCheckState = State.of(true);
    private final State<Float> previewSliderState = State.of(0.64f);
    private final State<String> previewInputState = State.of("iron_ingot");
    private final State<Boolean> previewToggleState = State.of(true);
    private final State<Float> previewScrollState = State.of(0.25f);

    public ETThemeConfigScreen(Screen parentScreen) {
        super(Component.literal("ETLib Theme Settings"));
        this.parentScreen = parentScreen;
    }

    private ETThemeOverrides buildDraftOverrides() {
        return new ETThemeOverrides(
                builtinThemeState.get(),
                Boolean.TRUE.equals(useCustomThemeState.get()),
                customThemeIdState.get(),
                ETThemeOverrides.parseOptionalColor(panelTintState.get()),
                ETThemeOverrides.parseOptionalColor(progressTintState.get()),
                fluidShowUnitState.get(),
                fluidFormatAmountState.get(),
                panelTextShadowState.get(),
                buttonTextShadowState.get(),
                inactiveTabInsetState.get(),
                disabledStyleState.get()
        );
    }

    private void refreshPreviewTheme() {
        if (uiRoot != null) {
            uiRoot.setTheme(buildDraftOverrides().resolve());
        }
    }

    @Override
    protected UIElement buildUI() {
        ETThemeOverrides initial = ETThemeConfig.currentOverrides();
        useCustomThemeState = State.of(initial.useCustomTheme());
        builtinThemeState = State.of(initial.builtinTheme());
        customThemeIdState = State.of(initial.customThemeId());
        panelTintState = State.of(ETThemeOverrides.formatOptionalColor(initial.panelTint()));
        progressTintState = State.of(ETThemeOverrides.formatOptionalColor(initial.progressFillTint()));
        fluidShowUnitState = State.of(initial.fluidShowUnit());
        fluidFormatAmountState = State.of(initial.fluidFormatAmount());
        panelTextShadowState = State.of(initial.panelTextShadow());
        buttonTextShadowState = State.of(initial.buttonTextShadow());
        inactiveTabInsetState = State.of(initial.inactiveTabInset());
        disabledStyleState = State.of(initial.disabledStyle());

        DynamicTabController previewTabs = new DynamicTabController(
                new TabEntry("preview_main", "Preview", IDrawable.solid(0xFF5DB4F5), () -> new UIElement()),
                new TabEntry("preview_alt", "Secondary Tab", IDrawable.solid(0xFF8E95A8), () -> new UIElement())
        );

        UIElement settingsCol = ETUI.column(c -> c.gap(5).width(168),
                ETUI.checkbox(useCustomThemeState)
                        .richLabel(Component.translatable("etlib.configuration.theme.useCustomTheme"))
                        .onChange(v -> refreshPreviewTheme()),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.builtinTheme")).width(76),
                        ETUI.dropdown(builtinThemeState, BUILTIN_THEMES)
                                .labelFormatter(ETThemeConfigScreen::formatBuiltinTheme)
                                .onSelect(v -> refreshPreviewTheme())
                                .enabledWhen(() -> !Boolean.TRUE.equals(useCustomThemeState.get()))
                                .width(88)
                ),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.customThemeId")).width(76),
                        ETUI.textField(customThemeIdState)
                                .placeholder("mod:theme_id")
                                .onSubmit(v -> refreshPreviewTheme())
                                .onBlur(v -> refreshPreviewTheme())
                                .enabledWhen(() -> Boolean.TRUE.equals(useCustomThemeState.get()))
                                .width(88)
                ),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.panelTint")).width(76),
                        ETUI.textField(panelTintState).placeholder("#RRGGBB").onSubmit(v -> refreshPreviewTheme()).onBlur(v -> refreshPreviewTheme()).width(88)
                ),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.progressFillTint")).width(76),
                        ETUI.textField(progressTintState).placeholder("#RRGGBB").onSubmit(v -> refreshPreviewTheme()).onBlur(v -> refreshPreviewTheme()).width(88)
                ),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.disabledStyle")).width(76),
                        ETUI.dropdown(disabledStyleState, DISABLED_STYLES)
                                .labelFormatter(ETThemeConfigScreen::formatDisabledStyle)
                                .onSelect(v -> refreshPreviewTheme())
                                .width(88)
                ),
                labeledTriDropdown("etlib.configuration.theme.fluidShowUnit", fluidShowUnitState),
                labeledTriDropdown("etlib.configuration.theme.fluidFormatAmount", fluidFormatAmountState),
                labeledTriDropdown("etlib.configuration.theme.panelTextShadow", panelTextShadowState),
                labeledTriDropdown("etlib.configuration.theme.buttonTextShadow", buttonTextShadowState),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.richLabel(Component.translatable("etlib.configuration.theme.inactiveTabInset")).width(76),
                        ETUI.intSlider(inactiveTabInsetState, -1, 4)
                                .formatInt(v -> v < 0 ? Component.translatable("etlib.theme_screen.default") : Component.literal(v + " px"))
                                .onChange(v -> refreshPreviewTheme())
                                .width(88)
                )
        );

        UIElement previewCol = ETUI.column(c -> c.gap(6).width(164),
                ETUI.richLabel(Component.translatable("etlib.theme_screen.preview")),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.ghostItemSlot(() -> null, s -> {}),
                        ETUI.fluidSlot(() -> null, () -> 2500L, () -> 16000L),
                        ETUI.solidProgressBar(previewSliderState).size(66, 10),
                        ETUI.iconToggle(previewToggleState, IDrawable.solid(0xFF5DB4F5)).iconPadding(4)
                ),
                ETUI.displayPanel(false)
                        .addLine(ETUI.label("DisplayPanel: 128 EU/t").onDark())
                        .addLine(ETUI.label("Status: Active").color(0xFF5AE68A))
                        .size(164, 34),
                ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                        ETUI.textField(previewInputState).placeholder("Search...").width(96),
                        ETUI.checkbox(previewCheckState, "Auto")
                ),
                ETUI.slider(previewSliderState, 0f, 1f)
                        .format(v -> Math.round(v * 100) + "%")
                        .width(164),
                ETUI.row(r -> r.gap(4),
                        ETUI.button("Normal").width(52),
                        ETUI.toggleButton(previewToggleState, "Toggle").width(52),
                        ETUI.button("Disabled").enabled(false).width(52)
                )
        );

        UIElement actionRow = ETUI.row(r -> r.gap(6).width(356),
                ETUI.richButton(Component.translatable("etlib.theme_screen.reset")).width(64).onClick(e -> {
                    useCustomThemeState.set(false);
                    builtinThemeState.set(ETThemeOverrides.DEFAULT.builtinTheme());
                    customThemeIdState.set("");
                    panelTintState.set("");
                    progressTintState.set("");
                    fluidShowUnitState.set(TriState.THEME_DEFAULT);
                    fluidFormatAmountState.set(TriState.THEME_DEFAULT);
                    panelTextShadowState.set(TriState.THEME_DEFAULT);
                    buttonTextShadowState.set(TriState.THEME_DEFAULT);
                    inactiveTabInsetState.set(-1);
                    disabledStyleState.set(DisabledStyle.THEME_DEFAULT);
                    refreshPreviewTheme();
                }),
                ETUI.spacer(1f),
                ETUI.richButton(Component.translatable("etlib.theme_screen.cancel")).width(64).onClick(e -> onClose()),
                ETUI.richButton(Component.translatable("etlib.theme_screen.save")).width(64).onClick(e -> {
                    ETThemeConfig.saveAndApply(buildDraftOverrides());
                    onClose();
                })
        );

        UIElement body = ETUI.column(c -> c.gap(8).padding(8),
                ETUI.row(r -> r.gap(10).alignCross(Align.START),
                        settingsCol,
                        ETUI.insetPanel(ETUI.column(c -> c.padding(6), previewCol))
                ),
                actionRow
        );

        UIElement rootEl = ETUI.window(w -> w
                .richTitleTab(Component.translatable("etlib.theme_screen.title"))
                .topRightTabs(previewTabs)
                .rightAttachment(ETUI.scrollBarEar(previewScrollState, 96), 24)
                .body(body)
        );

        rootEl.bindEffect(() -> {
            useCustomThemeState.get();
            builtinThemeState.get();
            customThemeIdState.get();
            panelTintState.get();
            progressTintState.get();
            fluidShowUnitState.get();
            fluidFormatAmountState.get();
            panelTextShadowState.get();
            buttonTextShadowState.get();
            inactiveTabInsetState.get();
            disabledStyleState.get();
            refreshPreviewTheme();
        });

        return rootEl;
    }

    private UIElement labeledTriDropdown(String labelKey, State<TriState> state) {
        return ETUI.row(r -> r.gap(4).alignCross(Align.CENTER),
                ETUI.richLabel(Component.translatable(labelKey)).width(76),
                ETUI.dropdown(state, TRI_STATES)
                        .labelFormatter(ETThemeConfigScreen::formatTriState)
                        .onSelect(v -> refreshPreviewTheme())
                        .width(88)
        );
    }

    private static Component formatBuiltinTheme(BuiltinTheme theme) {
        return Component.translatable("etlib.configuration.theme.builtinTheme.value." + theme.name() + ".name");
    }

    private static Component formatTriState(TriState ts) {
        return switch (ts) {
            case THEME_DEFAULT -> Component.translatable("etlib.theme_screen.default");
            case ENABLED -> Component.translatable("etlib.theme_screen.on");
            case DISABLED -> Component.translatable("etlib.theme_screen.off");
        };
    }

    private static Component formatDisabledStyle(DisabledStyle style) {
        return switch (style) {
            case THEME_DEFAULT -> Component.translatable("etlib.configuration.theme.disabledStyle.theme_default");
            case SOLID -> Component.translatable("etlib.configuration.theme.disabledStyle.solid");
            case HATCHED -> Component.translatable("etlib.configuration.theme.disabledStyle.hatched");
        };
    }

    @Override
    protected void init() {
        super.init();
        refreshPreviewTheme();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parentScreen);
    }
}
