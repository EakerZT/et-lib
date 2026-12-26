package xyz.eaker.etlib.ui;

import org.junit.jupiter.api.Test;
import xyz.eaker.etlib.api.ui.ETUI;
import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.core.UIRoot;
import xyz.eaker.etlib.ui.render.IUICanvas;
import xyz.eaker.etlib.ui.render.UITheme;
import xyz.eaker.etlib.ui.widget.InsetPanel;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InsetPanelTest {

    record FillCall(int x, int y, int w, int h, int color) {}

    private static IUICanvas recordingCanvas(UITheme theme, List<FillCall> fills) {
        return new IUICanvas() {
            @Override public UITheme theme() { return theme; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {
                fills.add(new FillCall(x, y, width, height, argb));
            }
            @Override public void drawBorder(int x, int y, int width, int height, int argb) {}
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
    void fixedOuterSizeSubtractsBorderForStretchedChild() {
        UIElement child = ETUI.spacer();
        InsetPanel panel = ETUI.insetPanel(child);
        panel.size(180, 100);

        UIRoot root = new UIRoot(ETUI.absolute(abs -> abs.put(panel, 0, 0)));
        root.resize(400, 300);
        root.layoutIfNeeded();

        assertEquals(new Rect(0, 0, 180, 100), panel.globalRect());
        assertEquals(new Rect(1, 1, 178, 98), child.globalRect());
    }

    @Test
    void unsizedPanelAddsBorderAroundFixedChild() {
        UIElement child = ETUI.spacer().size(180, 90);
        InsetPanel panel = ETUI.insetPanel(child);

        UIRoot root = new UIRoot(ETUI.absolute(abs -> abs.put(panel, 10, 20)));
        root.resize(400, 300);
        root.layoutIfNeeded();

        assertEquals(new Rect(10, 20, 182, 92), panel.globalRect());
        assertEquals(new Rect(11, 21, 180, 90), child.globalRect());
    }

    @Test
    void defaultTransparentInteriorDrawsOnlyBevelBorder() {
        UIElement child = ETUI.spacer().size(10, 8);
        InsetPanel panel = ETUI.insetPanel(child);
        UIRoot root = new UIRoot(ETUI.absolute(abs -> abs.put(panel, 5, 6)));
        root.resize(200, 200);
        root.layoutIfNeeded();

        List<FillCall> fills = new ArrayList<>();
        root.render(recordingCanvas(UITheme.VANILLA, fills));

        assertEquals(4, fills.size());
        assertEquals(new FillCall(5, 6, 11, 1, UITheme.VANILLA.slotDark()), fills.get(0));
        assertEquals(new FillCall(5, 6, 1, 9, UITheme.VANILLA.slotDark()), fills.get(1));
        assertEquals(new FillCall(6, 15, 11, 1, UITheme.VANILLA.slotLight()), fills.get(2));
        assertEquals(new FillCall(16, 7, 1, 9, UITheme.VANILLA.slotLight()), fills.get(3));
    }

    @Test
    void customFillColorDrawsInteriorInsideBorder() {
        UIElement child = ETUI.spacer().size(10, 8);
        InsetPanel panel = ETUI.insetPanel(p -> p.fillColor(0xFF112233), child);
        UIRoot root = new UIRoot(ETUI.absolute(abs -> abs.put(panel, 5, 6)));
        root.resize(200, 200);
        root.layoutIfNeeded();

        List<FillCall> fills = new ArrayList<>();
        root.render(recordingCanvas(UITheme.VANILLA, fills));

        assertEquals(5, fills.size());
        assertEquals(new FillCall(6, 7, 10, 8, 0xFF112233), fills.get(0));
    }
}
