package xyz.eaker.etlib.ui;

import org.junit.jupiter.api.Test;
import xyz.eaker.etlib.ui.core.DragSession;
import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.core.State;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.core.UIRoot;
import xyz.eaker.etlib.ui.render.ETThemeOverrides;
import xyz.eaker.etlib.ui.render.IDrawable;
import xyz.eaker.etlib.ui.render.TextureSpec;
import xyz.eaker.etlib.ui.render.ThemeSlot;
import xyz.eaker.etlib.ui.render.IUICanvas;
import xyz.eaker.etlib.ui.render.UITheme;
import xyz.eaker.etlib.ui.widget.Button;
import xyz.eaker.etlib.ui.widget.DisplayPanel;
import xyz.eaker.etlib.ui.widget.DynamicTabController;
import xyz.eaker.etlib.ui.widget.GhostItemSlot;
import xyz.eaker.etlib.ui.widget.InsetPanel;
import xyz.eaker.etlib.ui.widget.TabEntry;
import xyz.eaker.etlib.api.ui.ETUI;
import xyz.eaker.etlib.ui.widget.WindowFrame;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ThemeAndSeamTest {

    record DrawCall(String resourceId, int x, int y, int w, int h, int tint) {}

    private static IUICanvas recordingCanvas(UITheme theme, List<DrawCall> out) {
        return new IUICanvas() {
            @Override public UITheme theme() { return theme; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {
                out.add(new DrawCall(spec.resourceId(), x, y, width, height, tintArgb));
            }
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {}
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };
    }

    @Test
    void builtinThemesBindTexturesInheritAndSupportMultiplicativeTintAndCustomKeys() {
        UITheme.resetToBuiltins();
        assertSame(UITheme.MODERN_CLEAN, UITheme.global());
        assertEquals(
                List.of("vanilla", "dark", "modern", "modern_dark", "modern_clean", "modern_dark_clean"),
                List.copyOf(UITheme.all().keySet())
        );
        assertNull(UITheme.get("endless_tech"));

        assertEquals(34, UITheme.VANILLA.textures().size());
        assertEquals(34, UITheme.DARK.textures().size());
        assertEquals(49, UITheme.MODERN.textures().size());
        assertEquals(49, UITheme.MODERN_DARK.textures().size());
        assertEquals(49, UITheme.MODERN_CLEAN.textures().size());
        assertEquals(49, UITheme.MODERN_DARK_CLEAN.textures().size());

        // Directional active tabs/ears derive from 16x16 PANEL; directional inactive tabs derive from 16x16 TAB_INACTIVE_PANEL
        assertEquals("etlib:textures/gui/theme/vanilla/panel.png", UITheme.VANILLA.texture(ThemeSlot.TAB_ACTIVE).resourceId());
        assertEquals(16, UITheme.VANILLA.texture(ThemeSlot.TAB_ACTIVE).textureWidth());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.TAB_ACTIVE).borderBottom());
        assertEquals(12, UITheme.VANILLA.texture(ThemeSlot.TAB_ACTIVE).vHeight());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.BOTTOM_TAB_ACTIVE).borderTop());
        assertEquals(4, UITheme.VANILLA.texture(ThemeSlot.BOTTOM_TAB_ACTIVE).v());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.LEFT_EAR).borderRight());
        assertEquals(12, UITheme.VANILLA.texture(ThemeSlot.LEFT_EAR).uWidth());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.SCROLL_EAR).borderLeft());
        assertEquals(4, UITheme.VANILLA.texture(ThemeSlot.SCROLL_EAR).u());
        assertEquals("etlib:textures/gui/theme/vanilla/tab_inactive.png", UITheme.VANILLA.texture(ThemeSlot.TAB_INACTIVE).resourceId());
        assertEquals(16, UITheme.VANILLA.texture(ThemeSlot.TAB_INACTIVE).textureWidth());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.TAB_INACTIVE).borderBottom());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.LEFT_TAB_INACTIVE).borderRight());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.BOTTOM_TAB_INACTIVE).borderTop());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.RIGHT_TAB_INACTIVE).borderLeft());

        assertEquals(TextureSpec.Mode.UV, UITheme.VANILLA.texture(ThemeSlot.SCROLLBAR_THUMB).mode());
        assertEquals("etlib:textures/gui/theme/vanilla/scrollbar_thumb.png", UITheme.VANILLA.texture(ThemeSlot.SCROLLBAR_THUMB).resourceId());
        assertEquals("etlib:textures/gui/theme/vanilla/scrollbar_thumb_disabled.png", UITheme.VANILLA.texture(ThemeSlot.SCROLLBAR_THUMB_DISABLED).resourceId());
        assertEquals(12, UITheme.VANILLA.texture(ThemeSlot.SCROLLBAR_THUMB).textureWidth());
        assertEquals(15, UITheme.VANILLA.texture(ThemeSlot.SCROLLBAR_THUMB).textureHeight());
        assertEquals(0xFFFFFFFF, UITheme.DARK.tint(ThemeSlot.SCROLLBAR_THUMB));

        assertEquals(0xFFFFFFFF, UITheme.VANILLA.tint(ThemeSlot.PANEL));
        assertNotEquals(0xFFFFFFFF, UITheme.DARK.tint(ThemeSlot.PANEL));

        // Child theme inherits parent textures and adds custom mod slot key
        TextureSpec customFluid = TextureSpec.sprite("endlesstech:gui/fluid_slot");
        UITheme copper = UITheme.builder("copper", "Copper")
                .parent(UITheme.VANILLA)
                .tintPanelGroup(0xFFD98C5F)
                .texture("endlesstech:fluid_slot", customFluid)
                .build();

        assertEquals(UITheme.VANILLA.texture(ThemeSlot.PANEL), copper.texture(ThemeSlot.PANEL));
        assertEquals(0xFFD98C5F, copper.tint(ThemeSlot.PANEL));
        assertEquals(0xFFD98C5F, copper.tint(ThemeSlot.INNER_CORNER_TR));
        assertEquals(customFluid, copper.texture("endlesstech:fluid_slot"));

        // Multiplicative tint math & UIElement ancestor tint inheritance
        assertEquals(0xFF4080FF, TextureSpec.multiplyArgb(0xFFFFFFFF, 0xFF4080FF));
        assertEquals(0xFF404040, TextureSpec.multiplyArgb(0xFF808080, 0xFF808080));

        UIElement child = new UIElement().tint(0xFF808080);
        UIElement parent = ETUI.column(child).tint(0xFF808080);
        assertEquals(0xFF404040, child.effectiveTint());
    }

    @Test
    void windowFrameRendersExactInnerCornerPatchesBasedOnFlushAlignment() {
        DynamicTabController tabs = new DynamicTabController(
                new TabEntry("left_tab", "Left", IDrawable.solid(0xFFFF0000), () -> ETUI.label("L")),
                new TabEntry("right_tab", "Right", IDrawable.solid(0xFF00FF00), () -> ETUI.label("R"))
        );

        UIElement scrollEar = ETUI.scrollBarEar(State.of(0f), 72);
        WindowFrame window = ETUI.window(w -> w
                .titleTab("标题")
                .topRightTabs(tabs)
                .rightAttachment(scrollEar, 24)
                .body(ETUI.column(c -> c.size(176, 166)))
        );

        UIRoot root = new UIRoot(window);
        root.setTheme(UITheme.DARK);
        root.resize(400, 300);

        // Case 1: active tab is "right_tab" (flush on right edge, inset on left edge)
        tabs.select("right_tab");
        root.layoutIfNeeded();

        List<DrawCall> callsRight = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.DARK, callsRight));

        long tlCount1 = callsRight.stream().filter(c -> c.resourceId().endsWith("inner_corner_tl.png")).count();
        long trCount1 = callsRight.stream().filter(c -> c.resourceId().endsWith("inner_corner_tr.png")).count();
        long brCount1 = callsRight.stream().filter(c -> c.resourceId().endsWith("inner_corner_br.png")).count();

        // Expected:
        // - titleEar is recessed behind mainPanel (NO inner corner)
        // - right_tab (inset left, flush right): 1x TL
        // - scrollEar (inset top & bottom): 1x TR + 1x BR
        assertEquals(1, tlCount1, "Flush-right active tab should only need left inner corner (TL)");
        assertEquals(1, trCount1, "Only scroll ear top should emit 1 TR inner corner (title ear is recessed)");
        assertEquals(1, brCount1, "Scroll ear bottom should emit 1 BR inner corner");
        assertEquals(-1, window.titleEar().zIndex(), "Title ear should render behind mainPanel");
        assertEquals("etlib:textures/gui/theme/vanilla/tab_inactive.png",
                UITheme.VANILLA.texture(ThemeSlot.TITLE_EAR).resourceId(),
                "TITLE_EAR should derive from TAB_INACTIVE_PANEL without modifying textures");

        // All panel/corner textures should receive DARK panel tint
        assertTrue(callsRight.stream()
                .filter(c -> c.resourceId().endsWith("inner_corner_tl.png"))
                .allMatch(c -> c.tint() == UITheme.DARK.tint(ThemeSlot.INNER_CORNER_TL)));

        // Case 2: active tab is "left_tab" (inset on BOTH left and right edges)
        tabs.select("left_tab");
        root.layoutIfNeeded();

        List<DrawCall> callsLeft = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.DARK, callsLeft));

        long tlCount2 = callsLeft.stream().filter(c -> c.resourceId().endsWith("inner_corner_tl.png")).count();
        long trCount2 = callsLeft.stream().filter(c -> c.resourceId().endsWith("inner_corner_tr.png")).count();
        long brCount2 = callsLeft.stream().filter(c -> c.resourceId().endsWith("inner_corner_br.png")).count();

        // Expected: left_tab adds both TL and TR -> total TR becomes 2
        assertEquals(1, tlCount2);
        assertEquals(2, trCount2, "Middle/inset active tab must also emit right inner corner (TR)");
        assertEquals(1, brCount2);
    }

    @Test
    void windowFrameClampsTitleToLeaveRoomForThreeTabsAndUsesThreeSlotOverflowMode() {
        DynamicTabController tabs = new DynamicTabController(
                new TabEntry("t0", "Primary", IDrawable.solid(0xFFFF0000), () -> ETUI.label("0")),
                new TabEntry("t1", "Second", IDrawable.solid(0xFF00FF00), () -> ETUI.label("1")),
                new TabEntry("t2", "Third", IDrawable.solid(0xFF0000FF), () -> ETUI.label("2")),
                new TabEntry("t3", "Fourth", IDrawable.solid(0xFFFFFF00), () -> ETUI.label("3")),
                new TabEntry("t4", "Fifth", IDrawable.solid(0xFFFF00FF), () -> ETUI.label("4")),
                new TabEntry("t5", "Sixth", IDrawable.solid(0xFF00FFFF), () -> ETUI.label("5"))
        );

        String longTitle = "VeryVeryLongMachineTitleExceedingPanelWidthMinusThreeTabs";
        WindowFrame window = ETUI.window(w -> w
                .titleTab(longTitle)
                .topRightTabs(tabs)
                .body(ETUI.column(c -> c.size(176, 120)))
        );

        UIRoot root = new UIRoot(window);
        root.resize(400, 300);
        root.layoutIfNeeded();

        // 1. Title ear max width = 176 - (3*22 + 2*2) - 4 = 102px, truncated with full-title tooltip
        assertTrue(window.titleEar().globalRect().width() <= 102,
                "Title ear width should be clamped to <= panelW - 3 tabs - gap (102px)");
        assertTrue(window.titleLabel().isTruncated(), "Long title should report truncated=true");
        assertEquals(List.of(longTitle), window.titleEar().currentTooltip(),
                "Truncated title ear should expose full title as tooltip");

        // 2. Case 3 (>3 tabs & not enough space): [ ... ] [ t1 (flex) ] [ t0 (primary) ]
        assertNotNull(window.overflowTabButton());
        assertTrue(window.overflowTabButton().isVisible(), "Overflow '...' tab button should be visible");
        assertEquals(List.of("t1", "t0"),
                window.visibleTopTabEntries().stream().map(TabEntry::id).toList(),
                "Overflow mode order after '...' must be [flex(t1), primary(t0)]");
        assertEquals(List.of("t2", "t3", "t4", "t5"),
                window.overflowTopTabEntries().stream().map(TabEntry::id).toList());
        assertTrue(window.overflowTabButton().globalRect().x() > window.titleEar().globalRect().right(),
                "Leftmost '...' overflow button must not overlap title ear");

        // Selecting an overflowed tab (t4) replaces the middle flex slot and selects it
        tabs.select("t4");
        root.layoutIfNeeded();
        assertEquals(List.of("t4", "t0"),
                window.visibleTopTabEntries().stream().map(TabEntry::id).toList(),
                "Selecting t4 should put t4 in the middle flex slot while keeping primary t0 on the right");
        assertEquals(List.of("t1", "t2", "t3", "t5"),
                window.overflowTopTabEntries().stream().map(TabEntry::id).toList());

        // Switching back to primary t0 preserves t4 in the middle flex slot
        tabs.select("t0");
        root.layoutIfNeeded();
        assertEquals(List.of("t4", "t0"),
                window.visibleTopTabEntries().stream().map(TabEntry::id).toList(),
                "Returning to primary tab should preserve the last-used flex tab in the middle slot");

        // 3. Case 2 (>3 tabs, but left side has spare room so all 4 tabs fit without overflow)
        DynamicTabController fourTabs = new DynamicTabController(
                new TabEntry("a0", "A0", IDrawable.solid(0xFFFF0000), () -> ETUI.label("0")),
                new TabEntry("a1", "A1", IDrawable.solid(0xFF00FF00), () -> ETUI.label("1")),
                new TabEntry("a2", "A2", IDrawable.solid(0xFF0000FF), () -> ETUI.label("2")),
                new TabEntry("a3", "A3", IDrawable.solid(0xFFFFFF00), () -> ETUI.label("3"))
        );
        WindowFrame roomyWin = ETUI.window(w -> w
                .titleTab("Hi")
                .topRightTabs(fourTabs)
                .body(ETUI.column(c -> c.size(176, 120)))
        );
        UIRoot roomyRoot = new UIRoot(roomyWin);
        roomyRoot.resize(400, 300);
        roomyRoot.layoutIfNeeded();
        assertFalse(roomyWin.titleLabel().isTruncated());
        assertTrue(roomyWin.titleEar().currentTooltip().isEmpty(),
                "Non-truncated title ear should not show redundant tooltip");
        assertFalse(roomyWin.overflowTabButton().isVisible(),
                "When >3 tabs all fit beside a short title, overflow button should stay hidden");
        assertEquals(4, roomyWin.visibleTopTabEntries().size());
    }

    @Test
    void windowFrameMultipleLeftEarsEmitSeamlessInnerCorners() {
        UIElement topLeftEar = ETUI.leftEar(new UIElement().size(18, 36));
        UIElement bottomLeftEar = ETUI.leftEar(new UIElement().size(18, 36));

        WindowFrame window = ETUI.window(w -> w
                .body(new UIElement().size(180, 140))
                .addLeftEar(topLeftEar, 0)         // flush top, inset bottom -> 1x BL
                .addLeftEarBottom(bottomLeftEar, 0) // inset top, flush bottom -> 1x TL
        );

        UIRoot root = new UIRoot(window);
        root.setTheme(UITheme.DARK);
        root.resize(400, 300);
        root.layoutIfNeeded();

        Rect panel = window.mainPanelRect();
        assertEquals(panel.x() - topLeftEar.globalRect().width() + 3, topLeftEar.globalRect().x());
        assertEquals(panel.y(), topLeftEar.globalRect().y());
        assertEquals(panel.bottom(), bottomLeftEar.globalRect().bottom());

        List<DrawCall> calls = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.DARK, calls));

        long leftEarCalls = calls.stream()
                .filter(c -> c.resourceId().endsWith("panel.png") && c.w() == topLeftEar.globalRect().width() && c.h() == topLeftEar.globalRect().height())
                .count();
        long tlCount = calls.stream().filter(c -> c.resourceId().endsWith("inner_corner_tl.png")).count();
        long blCount = calls.stream().filter(c -> c.resourceId().endsWith("inner_corner_bl.png")).count();
        long straightCornerCalls = calls.stream()
                .filter(c -> c.resourceId().endsWith("panel.png") && c.w() == 4 && c.h() == 4)
                .count();

        assertEquals(2, leftEarCalls);
        assertEquals(1, tlCount, "Bottom-left ear (inset top) should emit 1 TL inner corner");
        assertEquals(1, blCount, "Top-left ear (inset bottom) should emit 1 BL inner corner");
        assertEquals(2, straightCornerCalls, "Flush top-left and bottom-left ears should replace 4x4 outer corners with straight edges");
    }

    @Test
    void windowFrameStandardLeftTabsSupportCustomSizeAndSeamlessInnerCorners() {
        DynamicTabController leftTabs = new DynamicTabController(
                new TabEntry("mod_a", "Mod A", IDrawable.solid(0xFF39C5BB), () -> new UIElement()),
                new TabEntry("mod_b", "Mod B", IDrawable.solid(0xFFE6A23C), () -> new UIElement())
        );

        WindowFrame window = ETUI.window(w -> w
                .body(new UIElement().size(200, 140))
                .leftTabSize(36, 32)
                .leftTabIconSize(24, 24)
                .leftTabGap(2)
                .leftTabOffsetY(6)
                .leftTabs(leftTabs)
        );

        UIRoot root = new UIRoot(window);
        root.setTheme(UITheme.VANILLA);
        root.resize(400, 300);
        root.layoutIfNeeded();

        Rect panel = window.mainPanelRect();
        Rect tabsRect = window.leftTabsRect();
        assertEquals(panel.x() - 36 + 3, tabsRect.x());
        assertEquals(panel.y() + 6, tabsRect.y());
        assertEquals(36, tabsRect.width());
        assertEquals(32 * 2 + 2, tabsRect.height());

        List<DrawCall> calls = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.VANILLA, calls));

        long activeCalls = calls.stream()
                .filter(c -> c.resourceId().endsWith("panel.png") && c.w() == 36 && c.h() == 32)
                .count();
        long inactiveCalls = calls.stream()
                .filter(c -> c.resourceId().endsWith("tab_inactive.png") && c.w() == 36 && c.h() == 32)
                .count();
        long tlCount = calls.stream().filter(c -> c.resourceId().endsWith("inner_corner_tl.png")).count();
        long blCount = calls.stream().filter(c -> c.resourceId().endsWith("inner_corner_bl.png")).count();

        assertEquals(1, activeCalls);
        assertEquals(1, inactiveCalls);
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.TAB_INACTIVE).borderBottom());
        assertEquals(0, UITheme.VANILLA.texture(ThemeSlot.LEFT_TAB_INACTIVE).borderRight());
        assertEquals(1, tlCount, "Inset active left tab should emit TL inner corner");
        assertEquals(1, blCount, "Inset active left tab should emit BL inner corner");
    }

    @Test
    void flushLeftEarMeetingFlushTopTabEmitsConcaveInnerCornerAndRespectsInactiveTabInset() {
        DynamicTabController topTabs = new DynamicTabController(
                new TabEntry("craft", "Craft", IDrawable.solid(0xFF00FF00), () -> new UIElement()),
                new TabEntry("smelt", "Smelt", IDrawable.solid(0xFFFF0000), () -> new UIElement())
        );
        topTabs.select("craft");
        UIElement leftEar = ETUI.leftEar(new UIElement().size(18, 36));

        WindowFrame window = ETUI.window(w -> w
                .body(new UIElement().size(180, 140))
                .tabAlign(xyz.eaker.etlib.ui.core.Align.START)
                .tabSize(24, 24)
                .topRightTabs(topTabs)
                .addLeftEar(leftEar, 0)
        );

        UITheme insetTheme = UITheme.builder("test:inset_tabs", "Inset Tabs")
                .parent(UITheme.VANILLA)
                .inactiveTabInset(2)
                .build();

        UIRoot root = new UIRoot(window);
        root.setTheme(insetTheme);
        root.resize(400, 300);
        root.layoutIfNeeded();

        Rect panel = window.mainPanelRect();
        List<DrawCall> calls = new ArrayList<>();
        root.renderBase(recordingCanvas(insetTheme, calls));

        // Cross-attachment junction at (panel.x(), panel.y()) must emit exactly 1 INNER_CORNER_TL
        long tlAtCorner = calls.stream()
                .filter(c -> c.resourceId().endsWith("inner_corner_tl.png") && c.x() == panel.x() && c.y() == panel.y())
                .count();
        assertEquals(1, tlAtCorner, "Flush left ear meeting flush top tab must emit INNER_CORNER_TL once at (panel.x, panel.y)");

        // Inactive tab must be shrunk inward by inactiveTabInset=2 (24 -> 22 height)
        boolean foundInsetInactive = calls.stream()
                .anyMatch(c -> c.resourceId().endsWith("tab_inactive.png") && c.w() == 24 && c.h() == 22);
        assertTrue(foundInsetInactive, "Inactive top tab should be inset by 2px according to theme.inactiveTabInset()");
    }

    @Test
    void themeMetricsAndBuilderAtlasHelpersDriveWindowAndWidgetGeometry() {
        UITheme flat = UITheme.builder("test:flat", "Flat")
                .parent(UITheme.DARK)
                .panelMetrics(1, 0, 2)
                .textShadows(true, false)
                .slotHighlightOutset(2)
                .scrollbarMetrics(2, 6, 20)
                .inputPadding(6)
                .atlas("mymod:textures/gui/flat_atlas.png", 128, 128, a -> a
                        .nineSlice(ThemeSlot.PANEL, 0, 0, 16, 16, 2)
                        .nineSlice(ThemeSlot.LEFT_EAR, 16, 0, 16, 16, 2, 2, 0, 2)
                        .uv(ThemeSlot.SCROLLBAR_THUMB, 32, 0, 6, 20))
                .build();

        assertEquals(1, flat.panelOverlap());
        assertEquals(0, flat.innerCornerSize());
        assertEquals(2, flat.earPadding());
        assertTrue(flat.panelTextShadow());
        assertFalse(flat.buttonTextShadow());
        assertEquals(2, flat.slotHighlightOutset());
        assertEquals(2, flat.scrollbarTrackPadding());
        assertEquals(6, flat.scrollbarThumbWidth());
        assertEquals(20, flat.scrollbarThumbHeight());
        assertEquals(6, flat.inputPadding());

        TextureSpec panelSpec = flat.texture(ThemeSlot.PANEL);
        assertEquals("mymod:textures/gui/flat_atlas.png", panelSpec.resourceId());
        assertEquals(128, panelSpec.textureWidth());
        assertEquals(2, panelSpec.borderLeft());

        // Rebind helpers preserve UV/9-slice geometry while rewriting texture paths
        UITheme reskinned = UITheme.builder("test:reskin", "Reskin")
                .parent(UITheme.VANILLA)
                .rebindTextures("etlib:textures/gui/theme/vanilla/", "mymod:textures/gui/custom/")
                .build();
        assertEquals("mymod:textures/gui/custom/panel.png", reskinned.texture(ThemeSlot.PANEL).resourceId());
        // Native sprites are not rewritten by rebindTextures
        assertEquals("minecraft:container/slot_highlight_front", reskinned.texture(ThemeSlot.SLOT_HIGHLIGHT_FRONT).resourceId());

        // WindowFrame respects panelOverlap=1, innerCornerSize=0 (no inner corner draws), earPadding=2
        UIElement leftEar = ETUI.leftEar(new UIElement().size(18, 20));
        WindowFrame window = ETUI.window(w -> w
                .body(new UIElement().size(160, 120))
                .addLeftEar(leftEar, 10)
        );
        UIRoot root = new UIRoot(window);
        root.setTheme(flat);
        root.resize(400, 300);
        root.layoutIfNeeded();

        Rect panel = window.mainPanelRect();
        assertEquals(18 + 2, leftEar.globalRect().width());
        assertEquals(20 + 2 * 2, leftEar.globalRect().height());
        assertEquals(panel.x() - leftEar.globalRect().width() + 1, leftEar.globalRect().x());

        List<DrawCall> calls = new ArrayList<>();
        root.renderBase(recordingCanvas(flat, calls));
        assertTrue(calls.stream().noneMatch(c -> c.resourceId().contains("inner_corner")),
                "innerCornerSize=0 should suppress all inner corner patch draws");
    }

    @Test
    void iconButtonSupportsDynamicIconSupplierAndLeftScrollBarEarUsesOpenRightSeam() {
        State<Boolean> playing = State.of(false);
        List<Integer> drawnColors = new ArrayList<>();
        IDrawable playIcon = (canvas, r) -> drawnColors.add(0xFF00FF00);
        IDrawable pauseIcon = (canvas, r) -> drawnColors.add(0xFFFF0000);

        xyz.eaker.etlib.ui.widget.IconButton btn = ETUI.iconButton(() -> playing.get() ? pauseIcon : playIcon)
                .iconPadding(4)
                .center();
        btn.size(20, 20);
        assertFalse(xyz.eaker.etlib.ui.widget.Button.class.isAssignableFrom(xyz.eaker.etlib.ui.widget.IconButton.class),
                "IconButton must be completely separate from Button");

        UIElement leftScroll = ETUI.scrollBarEar(State.of(0f), 60);
        WindowFrame window = ETUI.window(w -> w
                .body(ETUI.column(btn).size(120, 100))
                .addLeftEar(leftScroll, 10)
        );
        UIRoot root = new UIRoot(window);
        root.resize(400, 300);
        root.layoutIfNeeded();

        // center() takes priority over iconPadding(4): centers 16x16 inside 20x20 (+2, +2), NOT 12x12 (+4, +4)
        Rect iconRect = btn.resolveIconRect();
        assertEquals(btn.globalRect().x() + 2, iconRect.x());
        assertEquals(btn.globalRect().y() + 2, iconRect.y());
        assertEquals(16, iconRect.width());
        assertEquals(16, iconRect.height());

        List<TextureSpec> drawnSpecs = new ArrayList<>();
        IUICanvas spyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return UITheme.VANILLA; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {
                drawnSpecs.add(spec);
            }
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {}
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        root.renderBase(spyCanvas);
        assertEquals(List.of(0xFF00FF00), drawnColors);
        // Left-mounted scrollBarEar must automatically use open-right (borderRight == 0, borderLeft == 4)
        boolean foundOpenRight = drawnSpecs.stream()
                .anyMatch(s -> s.resourceId().endsWith("panel.png") && s.borderRight() == 0 && s.borderLeft() == 4);
        assertTrue(foundOpenRight, "scrollBarEar mounted via addLeftEar should automatically use open-right LEFT_EAR seam");

        playing.set(true);
        drawnColors.clear();
        root.renderBase(spyCanvas);
        assertEquals(List.of(0xFFFF0000), drawnColors, "Dynamic icon supplier should switch icon on next render");
    }

    @Test
    void texturedProgressBarSupportsLinearRegionCropAndRadialSweepModes() {
        TextureSpec empty = TextureSpec.full("mymod:textures/gui/arrow_empty.png", 22, 16);
        TextureSpec full = TextureSpec.full("mymod:textures/gui/arrow_full.png", 22, 16);
        State<Float> progress = State.of(0.5f);

        xyz.eaker.etlib.ui.widget.ProgressBar bar = ETUI.progressBar(progress, empty, full)
                .direction(xyz.eaker.etlib.ui.widget.ProgressBar.Direction.LEFT_TO_RIGHT);

        UIRoot root = new UIRoot(ETUI.column(bar));
        root.resize(100, 100);
        root.layoutIfNeeded();
        assertEquals(22, bar.globalRect().width());
        assertEquals(16, bar.globalRect().height());

        List<String> events = new ArrayList<>();
        IUICanvas spyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return UITheme.VANILLA; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {
                events.add("tex:" + spec.resourceId() + ":" + width + "x" + height);
            }
            @Override public void drawTextureRegion(TextureSpec spec, int x, int y, int width, int height,
                                                    int uOffset, int vOffset, int regionWidth, int regionHeight, int tintArgb) {
                events.add("region:" + x + "," + y + "," + width + "x" + height + "@" + uOffset + "," + vOffset + "," + regionWidth + "x" + regionHeight);
            }
            @Override public void drawTextureRadial(TextureSpec spec, int x, int y, int width, int height,
                                                    float p, float startAngleDeg, boolean clockwise, int tintArgb) {
                events.add("radial:" + p + ":" + startAngleDeg + ":" + clockwise);
            }
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {}
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        // 1. LEFT_TO_RIGHT at 50%: draws empty + cropped left half (11x16 @ 0,0)
        root.renderBase(spyCanvas);
        assertEquals(List.of("tex:mymod:textures/gui/arrow_empty.png:22x16", "region:0,0,11x16@0,0,11x16"), events);

        // 2. BOTTOM_TO_TOP at 50%: draws bottom half (y=8, h=8, vOffset=8)
        events.clear();
        bar.direction(xyz.eaker.etlib.ui.widget.ProgressBar.Direction.BOTTOM_TO_TOP);
        root.renderBase(spyCanvas);
        assertEquals(List.of("tex:mymod:textures/gui/arrow_empty.png:22x16", "region:0,8,22x8@0,8,22x8"), events);

        // 3. RADIAL_CW with startAngle=90
        events.clear();
        bar.direction(xyz.eaker.etlib.ui.widget.ProgressBar.Direction.RADIAL_CW).startAngle(90f);
        root.renderBase(spyCanvas);
        assertEquals(List.of("tex:mymod:textures/gui/arrow_empty.png:22x16", "radial:0.5:90.0:true"), events);

        // 4. RADIAL_CCW
        events.clear();
        bar.direction(xyz.eaker.etlib.ui.widget.ProgressBar.Direction.RADIAL_CCW).startAngle(0f);
        root.renderBase(spyCanvas);
        assertEquals(List.of("tex:mymod:textures/gui/arrow_empty.png:22x16", "radial:0.5:0.0:false"), events);

        // SolidProgressBar still works for pure solid-color bars
        xyz.eaker.etlib.ui.widget.SolidProgressBar solid = ETUI.solidProgressBar(progress).colors(0xFF222222, 0xFF00FF00);
        assertEquals(0.5f, solid.currentProgress(), 0.001f);
    }

    @Test
    void modernAndModernDarkThemesConfigureSharpLipGeometryNewSlotsAndHoverTextTokens() {
        for (UITheme theme : List.of(UITheme.MODERN, UITheme.MODERN_DARK)) {
            TextureSpec panel = theme.texture(ThemeSlot.PANEL);
            assertNotNull(panel);
            assertEquals(2, panel.borderLeft());
            assertEquals(2, panel.borderTop());
            assertEquals(2, panel.borderRight());
            assertEquals(4, panel.borderBottom(), "GTO-style panel must preserve 2px bottom lip (borderBottom=4)");
            assertEquals(2, theme.panelOverlap());
            assertEquals(4, theme.innerCornerSize());
            assertEquals(1, theme.slotHighlightOutset());
            assertEquals(-1, theme.buttonTextOffsetY());
            assertEquals(-1, theme.buttonHoverOffsetY());
            assertEquals(0, theme.buttonPressedOffsetY());
            assertEquals(2, theme.inactiveTabInset());
            assertFalse(theme.buttonHoverTextShadow());
            assertFalse(theme.buttonPressedTextShadow());
            assertNotEquals(theme.buttonText(), theme.buttonHoverText());
            assertNotNull(theme.texture(ThemeSlot.BUTTON_PRESSED));
            assertEquals(3, theme.texture(ThemeSlot.BUTTON_PRESSED).borderTop());
            assertEquals(3, theme.texture(ThemeSlot.BUTTON_PRESSED).borderBottom());
            assertNotNull(theme.texture(ThemeSlot.ICON_BUTTON_PRESSED));
            assertEquals(3, theme.texture(ThemeSlot.ICON_BUTTON_PRESSED).borderTop());
            assertEquals(3, theme.texture(ThemeSlot.ICON_BUTTON_PRESSED).borderBottom());
            assertNotNull(theme.texture(ThemeSlot.BUTTON_SELECTED));
            assertNotNull(theme.texture(ThemeSlot.BUTTON_SELECTED_HOVER));
            assertNotNull(theme.texture(ThemeSlot.DISPLAY_PANEL));
            assertNotNull(theme.texture(ThemeSlot.INSET_PANEL));
            assertNotNull(theme.texture(ThemeSlot.DRAG_TARGET_HIGHLIGHT));
            assertNotNull(theme.texture(ThemeSlot.DROPDOWN_OPTION_HOVER));
            assertNotNull(theme.texture(ThemeSlot.DROPDOWN_OPTION_SELECTED));
            assertNotNull(theme.texture(ThemeSlot.CHECKBOX_DISABLED));
            assertNotNull(theme.texture(ThemeSlot.SLIDER_HANDLE_DISABLED));
        }

        for (UITheme clean : List.of(UITheme.MODERN_CLEAN, UITheme.MODERN_DARK_CLEAN)) {
            TextureSpec panel = clean.texture(ThemeSlot.PANEL);
            assertNotNull(panel);
            assertEquals(2, panel.borderLeft());
            assertEquals(2, panel.borderTop());
            assertEquals(2, panel.borderRight());
            assertEquals(2, panel.borderBottom(), "Clean variants must have symmetric 2px border (no 2px bottom lip)");
            assertEquals(2, clean.panelOverlap());
            assertEquals(4, clean.innerCornerSize());
            assertEquals(0, clean.buttonTextOffsetY());
            assertEquals(0, clean.buttonHoverOffsetY());
            assertEquals(0, clean.buttonPressedOffsetY());
            assertEquals(2, clean.texture(ThemeSlot.BUTTON).borderBottom());
            assertEquals(2, clean.texture(ThemeSlot.BUTTON_PRESSED).borderTop());
            assertEquals(2, clean.texture(ThemeSlot.BUTTON_PRESSED).borderBottom());
            assertEquals(2, clean.texture(ThemeSlot.ICON_BUTTON).borderBottom());
            assertEquals(2, clean.texture(ThemeSlot.ICON_BUTTON_PRESSED).borderTop());
            assertEquals(2, clean.texture(ThemeSlot.SLIDER_HANDLE).borderBottom());
            assertFalse(clean.buttonHoverTextShadow());
            assertFalse(clean.buttonPressedTextShadow());
        }

        // Verify Button uses buttonHoverText, buttonHoverTextShadow=false, buttonTextOffsetY=-1, and BUTTON_SELECTED
        record TextCall(String text, int y, int color, boolean shadow) {}
        List<DrawCall> texCalls = new ArrayList<>();
        List<TextCall> textCalls = new ArrayList<>();
        IUICanvas spyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return UITheme.MODERN_DARK; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {
                texCalls.add(new DrawCall(spec.resourceId(), x, y, width, height, tintArgb));
            }
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {
                textCalls.add(new TextCall(text, y, argb, shadow));
            }
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        Button hoverBtn = ETUI.button("Hover");
        Button selBtn = ETUI.button("Sel").selectedWhen(() -> true);
        DisplayPanel display = ETUI.displayPanel(false);
        display.size(60, 24);
        InsetPanel inset = ETUI.insetPanel(new UIElement().size(20, 20));
        GhostItemSlot<String> ghost = ETUI.ghostItemSlot(() -> null, s -> {});
        ghost.size(24, 24);

        UIRoot root = new UIRoot(ETUI.column(hoverBtn, selBtn, display, inset, ghost));
        root.setTheme(UITheme.MODERN_DARK);
        root.resize(200, 200);
        root.layoutIfNeeded();

        // Hover over hoverBtn
        root.onMouseMove(hoverBtn.globalRect().x() + 4, hoverBtn.globalRect().y() + 4);
        root.renderBase(spyCanvas);

        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/button_hover.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/button_selected.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/display_panel.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/inset_panel.png")));

        TextCall hoverText = textCalls.stream().filter(t -> t.text().equals("Hover")).findFirst().orElseThrow();
        assertEquals(UITheme.MODERN_DARK.buttonHoverText(), hoverText.color());
        assertFalse(hoverText.shadow(), "MODERN_DARK ice-blue hover button must disable text shadow");

        // Pressing hoverBtn switches texture to button_pressed.png and shifts text down by +1px
        texCalls.clear();
        textCalls.clear();
        root.onMouseDown(hoverBtn.globalRect().x() + 4, hoverBtn.globalRect().y() + 4, 0);
        root.renderBase(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/button_pressed.png")));
        TextCall pressedText = textCalls.stream().filter(t -> t.text().equals("Hover")).findFirst().orElseThrow();
        assertEquals(hoverText.y() + 1, pressedText.y(), "Non-clean pressed button must depress text by 1px");
        assertFalse(pressedText.shadow());
        root.onMouseUp(hoverBtn.globalRect().x() + 4, hoverBtn.globalRect().y() + 4, 0);

        // Non-16x16 slot highlight must still use themed highlight textures
        texCalls.clear();
        root.onMouseMove(ghost.globalRect().x() + 4, ghost.globalRect().y() + 4);
        root.renderBase(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/slot_highlight_back.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/slot_highlight_front.png")));

        // Drag target highlight uses DRAG_TARGET_HIGHLIGHT texture
        texCalls.clear();
        root.startDrag(DragSession.of("iron", IDrawable.solid(0xFFFFFFFF)));
        root.renderOverlays(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern_dark/drag_target_highlight.png")));
    }

    @Test
    void themeOverridesLayerCleanlyWithoutMutatingRegisteredBaseThemes() {
        UITheme.resetToBuiltins();

        // Default overrides return exact base theme instance (builtin dropdown active when useCustomTheme=false)
        ETThemeOverrides noOverrides = new ETThemeOverrides(
                ETThemeOverrides.BuiltinTheme.MODERN_DARK,
                false,
                "vanilla",
                null, null,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                -1,
                ETThemeOverrides.DisabledStyle.THEME_DEFAULT
        );
        assertEquals("modern_dark", noOverrides.themeId(), "When useCustomTheme=false, customThemeId must be ignored");
        assertSame(UITheme.MODERN_DARK, noOverrides.resolve());

        // When useCustomTheme=true, customThemeId takes precedence (and falls back to builtinTheme if unknown)
        ETThemeOverrides customThemeEnabled = new ETThemeOverrides(
                ETThemeOverrides.BuiltinTheme.MODERN_DARK,
                true,
                "vanilla",
                null, null,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                -1,
                ETThemeOverrides.DisabledStyle.THEME_DEFAULT
        );
        assertEquals("vanilla", customThemeEnabled.themeId());
        assertSame(UITheme.VANILLA, customThemeEnabled.resolve());

        ETThemeOverrides unknownCustomTheme = new ETThemeOverrides(
                ETThemeOverrides.BuiltinTheme.MODERN_DARK,
                true,
                "nonexistent:pack_theme",
                null, null,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                -1,
                ETThemeOverrides.DisabledStyle.THEME_DEFAULT
        );
        assertSame(UITheme.MODERN_DARK, unknownCustomTheme.resolve(), "Unknown custom theme should fall back to builtinTheme");

        // Custom overrides produce a derived theme while leaving UITheme.MODERN_DARK untouched
        ETThemeOverrides custom = new ETThemeOverrides(
                ETThemeOverrides.BuiltinTheme.MODERN_DARK,
                false,
                "",
                0xFF2F455E,
                0xFF39C5BB,
                ETThemeOverrides.TriState.ENABLED,
                ETThemeOverrides.TriState.DISABLED,
                ETThemeOverrides.TriState.ENABLED,
                ETThemeOverrides.TriState.DISABLED,
                0,
                ETThemeOverrides.DisabledStyle.HATCHED
        );
        UITheme resolved = custom.resolve();
        assertNotSame(UITheme.MODERN_DARK, resolved);
        assertEquals("modern_dark", resolved.id());
        assertEquals(0xFF2F455E, resolved.tint(ThemeSlot.PANEL));
        assertEquals(0xFF2F455E, resolved.tint(ThemeSlot.INNER_CORNER_TL));
        assertEquals(0xFF39C5BB, resolved.tint(ThemeSlot.PROGRESS_FILL));
        assertEquals(0xFF39C5BB, resolved.progressFill());
        assertTrue(resolved.fluidShowUnit());
        assertFalse(resolved.fluidFormatAmount());
        assertTrue(resolved.panelTextShadow());
        assertFalse(resolved.buttonTextShadow());
        assertEquals(0, resolved.inactiveTabInset());
        assertEquals(UITheme.DEFAULT_DISABLED_HATCH, resolved.texture(ThemeSlot.DISABLED_OVERLAY));
        assertTrue(resolved.texture(ThemeSlot.DISABLED_OVERLAY).tiled());

        // Disabled button renders tiled DISABLED_OVERLAY when HATCHED, and omits it when SOLID
        Button disabledBtn = ETUI.button("Off").enabled(false);
        disabledBtn.size(60, 18);
        UIRoot root = new UIRoot(ETUI.column(disabledBtn));
        root.setTheme(resolved);
        root.resize(120, 60);
        root.layoutIfNeeded();

        List<DrawCall> hatchedCalls = new ArrayList<>();
        root.renderBase(recordingCanvas(resolved, hatchedCalls));
        assertTrue(hatchedCalls.stream().anyMatch(c ->
                c.resourceId().endsWith("disabled_hatch_overlay.png")
                        && c.x() == disabledBtn.globalRect().x() + 2
                        && c.y() == disabledBtn.globalRect().y() + 2
                        && c.w() == 56 && c.h() == 14));

        ETThemeOverrides solidOverride = new ETThemeOverrides(
                ETThemeOverrides.BuiltinTheme.MODERN_DARK,
                false,
                "",
                null, null,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                ETThemeOverrides.TriState.THEME_DEFAULT,
                -1,
                ETThemeOverrides.DisabledStyle.SOLID
        );
        UITheme solidResolved = solidOverride.applyTo(resolved);
        assertNull(solidResolved.texture(ThemeSlot.DISABLED_OVERLAY));
        List<DrawCall> solidCalls = new ArrayList<>();
        root.setTheme(solidResolved);
        root.renderBase(recordingCanvas(solidResolved, solidCalls));
        assertTrue(solidCalls.stream().noneMatch(c -> c.resourceId().endsWith("disabled_hatch_overlay.png")));

        // Base theme remains untouched
        assertEquals(0xFFFFFFFF, UITheme.MODERN_DARK.tint(ThemeSlot.PANEL));
        assertNull(UITheme.MODERN_DARK.texture(ThemeSlot.DISABLED_OVERLAY));
        assertFalse(UITheme.MODERN_DARK.fluidShowUnit());
        assertTrue(UITheme.MODERN_DARK.fluidFormatAmount());
        assertEquals(2, UITheme.MODERN_DARK.inactiveTabInset());

        // Hex color helper roundtrip
        assertEquals(0xFF39C5BB, ETThemeOverrides.parseOptionalColor("#39C5BB"));
        assertEquals(0x8039C5BB, ETThemeOverrides.parseOptionalColor("#8039C5BB"));
        assertNull(ETThemeOverrides.parseOptionalColor(""));
        assertNull(ETThemeOverrides.parseOptionalColor("not-a-color"));
        assertEquals("#39C5BB", ETThemeOverrides.formatOptionalColor(0xFF39C5BB));
        assertEquals("#8039C5BB", ETThemeOverrides.formatOptionalColor(0x8039C5BB));
    }

    @Test
    void toggleButtonUsesDedicatedSlotsSafeIconOffsetAndDropdownPopupRespectsPanelBottomLip() {
        State<Boolean> on = State.of(false);
        List<Integer> iconYDraws = new ArrayList<>();
        IDrawable fullIcon = (canvas, r) -> iconYDraws.add(r.y());

        xyz.eaker.etlib.ui.widget.ToggleButton textToggle = ETUI.toggleButton(on, "On", "Off");
        xyz.eaker.etlib.ui.widget.ToggleButton iconToggle = ETUI.iconToggle(on, fullIcon);
        iconToggle.size(16, 16);

        State<String> ddState = State.of("A");
        xyz.eaker.etlib.ui.widget.Dropdown<String> dropdown = ETUI.dropdown(ddState, List.of("A", "B", "C"));

        UIRoot root = new UIRoot(ETUI.column(textToggle, iconToggle, dropdown));
        root.setTheme(UITheme.MODERN);
        root.resize(240, 200);
        root.layoutIfNeeded();

        record TextDraw(String text, int y, int color) {}
        List<DrawCall> texCalls = new ArrayList<>();
        List<TextDraw> textCalls = new ArrayList<>();
        IUICanvas spyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return root.theme(); }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {
                texCalls.add(new DrawCall(spec.resourceId(), x, y, width, height, tintArgb));
            }
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {
                textCalls.add(new TextDraw(text, y, argb));
            }
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        // 1. OFF state on MODERN: tight 16x16 icon must NOT shift upward above button top edge
        root.renderBase(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern/button.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern/icon_button.png")));
        assertEquals(List.of(iconToggle.globalRect().y()), iconYDraws,
                "16x16 icon inside 16x16 button must stay at y+0 when OFF (no top-border clipping)");
        TextDraw offText = textCalls.stream().filter(t -> t.text().equals("Off")).findFirst().orElseThrow();

        // 2. Click iconToggle -> toggles to ON, renders toggle_on / icon_toggle_on, shifts text & icon down +1px
        int cx = iconToggle.globalRect().x() + 4;
        int cy = iconToggle.globalRect().y() + 4;
        root.onMouseMove(cx, cy);
        root.onMouseDown(cx, cy, 0);
        root.onMouseUp(cx, cy, 0);
        assertTrue(on.get());
        root.onMouseMove(230, 190); // move hover away from all children

        texCalls.clear();
        textCalls.clear();
        iconYDraws.clear();
        root.renderBase(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern/toggle_on.png")));
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern/icon_toggle_on.png")));
        assertEquals(List.of(iconToggle.globalRect().y() + 1), iconYDraws,
                "ON toggle on MODERN must depress tight 16x16 icon down by +1px");
        TextDraw onText = textCalls.stream().filter(t -> t.text().equals("On")).findFirst().orElseThrow();
        assertEquals(offText.y() + 1, onText.y(), "ON toggle text on MODERN must depress by +1px");
        assertEquals(UITheme.MODERN.buttonText(), onText.color(),
                "Dedicated toggle_on keeps original button face so text must keep buttonText color");

        // 2b. Hover ON textToggle -> renders toggle_on_hover.png with buttonHoverText
        texCalls.clear();
        textCalls.clear();
        root.onMouseMove(textToggle.globalRect().x() + 4, textToggle.globalRect().y() + 4);
        root.renderBase(spyCanvas);
        assertTrue(texCalls.stream().anyMatch(c -> c.resourceId().endsWith("modern/toggle_on_hover.png")));
        TextDraw onHoverText = textCalls.stream().filter(t -> t.text().equals("On")).findFirst().orElseThrow();
        assertEquals(UITheme.MODERN.buttonHoverText(), onHoverText.color());

        // 3. Dropdown popup container on MODERN (borderBottom=4) must have paddingBottom >= 4 so last option doesn't cover 2px lip
        dropdown.open();
        root.layoutIfNeeded();
        UIElement popupContainer = root.overlays().entries(xyz.eaker.etlib.ui.core.OverlayLayer.POPOVER).get(0).content();
        assertEquals(4, popupContainer.padding().bottom(), "MODERN dropdown popup must reserve 4px bottom padding for panel lip");
        dropdown.close();

        // 4. On MODERN_CLEAN (borderBottom=2), popup bottom padding is 2px and ON icon stays at y+0
        root.setTheme(UITheme.MODERN_CLEAN);
        iconYDraws.clear();
        root.renderBase(spyCanvas);
        assertEquals(List.of(iconToggle.globalRect().y()), iconYDraws,
                "MODERN_CLEAN has no 2px lip so ON icon must stay at y+0");
        dropdown.open();
        root.layoutIfNeeded();
        UIElement cleanPopup = root.overlays().entries(xyz.eaker.etlib.ui.core.OverlayLayer.POPOVER).get(0).content();
        assertEquals(2, cleanPopup.padding().bottom(), "MODERN_CLEAN dropdown popup should use 2px bottom padding");
        dropdown.close();
    }

    @Test
    void maskIconsAutoTintForLightDarkHoverAndDisabledWhileColorIconsStayUntouched() {
        TextureSpec maskSpec = TextureSpec.full("test:icons/arrow_mask.png", 9, 7);
        TextureSpec colorSpec = TextureSpec.full("test:icons/wrench_color.png", 16, 16);

        xyz.eaker.etlib.ui.widget.IconButton maskBtn = ETUI.maskIconButton(maskSpec);
        xyz.eaker.etlib.ui.widget.IconButton colorBtn = ETUI.iconButton(IDrawable.color(colorSpec));
        xyz.eaker.etlib.ui.widget.IconButton disabledMaskBtn = ETUI.maskIconButton(maskSpec).enabled(false);

        UIRoot root = new UIRoot(ETUI.row(maskBtn, colorBtn, disabledMaskBtn));
        root.setTheme(UITheme.MODERN);
        root.resize(120, 40);
        root.layoutIfNeeded();

        // 1. Light theme (MODERN): mask gets dark buttonText with no shadow; color stays 0xFFFFFFFF
        List<DrawCall> lightCalls = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.MODERN, lightCalls));
        List<DrawCall> lightMaskDraws = lightCalls.stream()
                .filter(c -> c.resourceId().equals("test:icons/arrow_mask.png") && c.x() == maskBtn.globalRect().x())
                .toList();
        assertEquals(1, lightMaskDraws.size(), "MODERN has buttonTextShadow=false, so mask should draw once without shadow");
        assertEquals(UITheme.MODERN.iconColor(), lightMaskDraws.get(0).tint());
        assertEquals(0xFF403E53, UITheme.MODERN.iconColor());

        DrawCall lightColorDraw = lightCalls.stream()
                .filter(c -> c.resourceId().equals("test:icons/wrench_color.png"))
                .findFirst().orElseThrow();
        assertEquals(0xFFFFFFFF, lightColorDraw.tint(), "Color icon must stay completely untinted");

        // 2. Dark theme (MODERN_DARK): mask becomes bright iconColor + 1px drop shadow; disabled uses iconDisabledColor
        root.setTheme(UITheme.MODERN_DARK);
        List<DrawCall> darkCalls = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.MODERN_DARK, darkCalls));
        List<DrawCall> darkMaskDraws = darkCalls.stream()
                .filter(c -> c.resourceId().equals("test:icons/arrow_mask.png")
                        && c.x() >= maskBtn.globalRect().x() && c.x() <= maskBtn.globalRect().x() + 1)
                .toList();
        assertEquals(2, darkMaskDraws.size(), "MODERN_DARK has buttonTextShadow=true, so mask should draw shadow + foreground");
        assertEquals(IDrawable.shadowColor(UITheme.MODERN_DARK.iconColor()), darkMaskDraws.get(0).tint());
        assertEquals(UITheme.MODERN_DARK.iconColor(), darkMaskDraws.get(1).tint());

        assertTrue(darkCalls.stream().anyMatch(c ->
                c.resourceId().equals("test:icons/arrow_mask.png")
                        && c.x() == disabledMaskBtn.globalRect().x()
                        && c.tint() == UITheme.MODERN_DARK.iconDisabledColor()));

        // 3. Hover on MODERN_DARK keeps mask icon steady (stays bright iconColor + shadow, no jarring hover flip)
        root.onMouseMove(maskBtn.globalRect().x() + 4, maskBtn.globalRect().y() + 4);
        List<DrawCall> hoverCalls = new ArrayList<>();
        root.renderBase(recordingCanvas(UITheme.MODERN_DARK, hoverCalls));
        List<DrawCall> hoverMaskDraws = hoverCalls.stream()
                .filter(c -> c.resourceId().equals("test:icons/arrow_mask.png")
                        && c.x() >= maskBtn.globalRect().x() && c.x() <= maskBtn.globalRect().x() + 1)
                .toList();
        assertEquals(2, hoverMaskDraws.size(), "Mask icon stays steady with shadow on hover");
        assertEquals(UITheme.MODERN_DARK.iconColor(), hoverMaskDraws.get(1).tint());
    }

    @Test
    void semanticThemeTextColorsAdaptAutomaticallyAcrossLightAndDarkThemes() {
        xyz.eaker.etlib.ui.widget.Label primary = ETUI.label("P").primary();
        xyz.eaker.etlib.ui.widget.Label secondary = ETUI.label("S").secondary();
        xyz.eaker.etlib.ui.widget.Label muted = ETUI.label("M").muted();
        xyz.eaker.etlib.ui.widget.Label accent = ETUI.label("A").accent();
        xyz.eaker.etlib.ui.widget.Label success = ETUI.label("OK").success();
        xyz.eaker.etlib.ui.widget.Label danger = ETUI.label("ERR").danger();
        xyz.eaker.etlib.ui.widget.Label onDark = ETUI.label("D").onDark();

        UIRoot root = new UIRoot(ETUI.column(primary, secondary, muted, accent, success, danger, onDark));
        root.resize(120, 120);
        root.layoutIfNeeded();

        java.util.Map<String, Integer> colors = new java.util.LinkedHashMap<>();
        IUICanvas spyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return root.theme(); }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {}
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {
                colors.put(text, argb);
            }
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        root.setTheme(UITheme.MODERN);
        root.renderBase(spyCanvas);
        assertEquals(UITheme.MODERN.textPrimary(), colors.get("P"));
        assertEquals(UITheme.MODERN.textSecondary(), colors.get("S"));
        assertEquals(UITheme.MODERN.textMuted(), colors.get("M"));
        assertEquals(UITheme.MODERN.textAccent(), colors.get("A"));
        assertEquals(UITheme.MODERN.textSuccess(), colors.get("OK"));
        assertEquals(UITheme.MODERN.textDanger(), colors.get("ERR"));
        assertEquals(UITheme.MODERN.textOnDark(), colors.get("D"));

        // Switching to MODERN_DARK updates every semantic label color automatically without rebuilding UI
        colors.clear();
        root.setTheme(UITheme.MODERN_DARK);
        root.renderBase(spyCanvas);
        assertEquals(UITheme.MODERN_DARK.textPrimary(), colors.get("P"));
        assertEquals(UITheme.MODERN_DARK.textSecondary(), colors.get("S"));
        assertEquals(UITheme.MODERN_DARK.textAccent(), colors.get("A"));
        assertEquals(UITheme.MODERN_DARK.textSuccess(), colors.get("OK"));
        assertEquals(UITheme.MODERN_DARK.textDanger(), colors.get("ERR"));
        assertNotEquals(UITheme.MODERN.textPrimary(), UITheme.MODERN_DARK.textPrimary());
        assertNotEquals(UITheme.MODERN.textAccent(), UITheme.MODERN_DARK.textAccent());
    }

    @Test
    void languageFilesAreValidJsonAndContainAllThemeConfigTranslations() throws Exception {
        for (String lang : List.of("en_us", "zh_cn")) {
            String path = "/assets/etlib/lang/" + lang + ".json";
            try (var stream = ThemeAndSeamTest.class.getResourceAsStream(path)) {
                assertNotNull(stream, "Missing lang resource: " + path);
                String json = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                com.google.gson.JsonObject obj = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
                assertTrue(obj.has("etlib.configuration.title"), lang + " missing title");
                assertTrue(obj.has("etlib.configuration.section.etlib.client.toml.title"), lang + " missing section title");
                assertTrue(obj.has("etlib.configuration.theme.useCustomTheme"), lang + " missing useCustomTheme key");
                assertTrue(obj.has("etlib.configuration.theme.builtinTheme"), lang + " missing builtinTheme key");
                assertTrue(obj.has("etlib.configuration.theme.builtinTheme.value.MODERN_CLEAN.name"), lang + " missing builtinTheme enum value");
                assertTrue(obj.has("etlib.configuration.theme.customThemeId"), lang + " missing customThemeId key");
                assertTrue(obj.has("etlib.configuration.theme.disabledStyle"), lang + " missing disabledStyle key");
                assertTrue(obj.has("etlib.configuration.theme.disabledStyle.value.HATCHED.name"), lang + " missing disabledStyle enum value");
                assertTrue(obj.has("etlib.configuration.theme.fluidShowUnit.value.THEME_DEFAULT.name"), lang + " missing fluidShowUnit enum value");
            }
        }
    }
}
