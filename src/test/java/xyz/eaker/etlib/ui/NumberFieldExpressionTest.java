package xyz.eaker.etlib.ui;

import org.junit.jupiter.api.Test;
import xyz.eaker.etlib.api.ui.ETUI;
import xyz.eaker.etlib.ui.core.MathExpressionParser;
import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.core.UIRoot;
import xyz.eaker.etlib.ui.render.IUICanvas;
import xyz.eaker.etlib.ui.render.TextureSpec;
import xyz.eaker.etlib.ui.render.UITheme;
import xyz.eaker.etlib.ui.widget.NumberField;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NumberFieldExpressionTest {

    private static final int KEY_ENTER = 257;
    private static final int KEY_UP = 265;

    private static void typeString(UIRoot root, String s) {
        for (int i = 0; i < s.length(); i++) {
            root.onCharTyped(s.charAt(i), 0);
        }
    }

    @Test
    void defaultUnitsSupportCaseInsensitiveDecimalPrefixesAndExcludeB() {
        assertEquals(OptionalLong.of(2_000L), MathExpressionParser.parseLongClamped("2k", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(2_000L), MathExpressionParser.parseLongClamped("2K", Long.MIN_VALUE, Long.MAX_VALUE));
        // Lowercase 'm' must be Mega (10^6), never Milli (10^-3)
        assertEquals(OptionalLong.of(1_500_000L), MathExpressionParser.parseLongClamped("1.5m", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(1_500_000L), MathExpressionParser.parseLongClamped("1.5M", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(3_000_000_000L), MathExpressionParser.parseLongClamped("3g", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(4_000_000_000_000L), MathExpressionParser.parseLongClamped("4t", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(5_000_000_000_000_000L), MathExpressionParser.parseLongClamped("5p", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(2_000_000_000_000_000_000L), MathExpressionParser.parseLongClamped("2x", Long.MIN_VALUE, Long.MAX_VALUE));

        // Chained suffixes & tight binding before division
        assertEquals(OptionalLong.of(1_000_000L), MathExpressionParser.parseLongClamped("1kk", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(3_000L), MathExpressionParser.parseLongClamped("(1 + 2)k", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(5_000L), MathExpressionParser.parseLongClamped("10m / 2k", Long.MIN_VALUE, Long.MAX_VALUE));

        // 'b'/'B' omitted by default to avoid Bucket ambiguity; standalone unit letters without numbers rejected
        assertTrue(MathExpressionParser.parseDecimal("2b").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("2B").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("k").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("m").isEmpty());
    }

    @Test
    void operatorsPrecedenceTruncationAndScientificNotation() {
        assertEquals(OptionalLong.of(1056L), MathExpressionParser.parseLongClamped("64 * 16 + 32", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(14L), MathExpressionParser.parseLongClamped("2(3 + 4)", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(21L), MathExpressionParser.parseLongClamped("(1 + 2)(3 + 4)", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(6000L), MathExpressionParser.parseLongClamped("2k(3)", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(36L), MathExpressionParser.parseLongClamped("100 % 64", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(1_002_500L), MathExpressionParser.parseLongClamped("1_000_000 + 2_500", Long.MIN_VALUE, Long.MAX_VALUE));

        // Power associativity, unary minus precedence, negative & fractional exponents
        assertEquals(OptionalLong.of(1024L), MathExpressionParser.parseLongClamped("2 ^ 10", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(512L), MathExpressionParser.parseLongClamped("2 ^ 3 ^ 2", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(-4L), MathExpressionParser.parseLongClamped("-2 ^ 2", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(4L), MathExpressionParser.parseLongClamped("(-2) ^ 2", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(125L), MathExpressionParser.parseLongClamped("1000 * 2 ^ -3", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(4L), MathExpressionParser.parseLongClamped("16 ^ 0.5", Long.MIN_VALUE, Long.MAX_VALUE));

        // Truncation toward zero (GTNH behavior)
        assertEquals(OptionalLong.of(3L), MathExpressionParser.parseLongClamped("10 / 3", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(-3L), MathExpressionParser.parseLongClamped("-10 / 3", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(2L), MathExpressionParser.parseLongClamped("2.999", Long.MIN_VALUE, Long.MAX_VALUE));

        // Scientific notation & incomplete '1e' rejection
        assertEquals(OptionalLong.of(1_000_000L), MathExpressionParser.parseLongClamped("1e6", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(15L), MathExpressionParser.parseLongClamped("1.5e-2 * 1000", Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(OptionalLong.of(10_000L), MathExpressionParser.parseLongClamped("1E+4", Long.MIN_VALUE, Long.MAX_VALUE));
        assertTrue(MathExpressionParser.parseDecimal("1e").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("1e+").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("1e-").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("_100").isEmpty());
        assertTrue(MathExpressionParser.parseDecimal("100_").isEmpty());
    }

    @Test
    void preservesFull64BitLongPrecisionAndGuardsPathologicalInputs() {
        // Values > 2^53 where double would lose unit precision
        assertEquals(
                OptionalLong.of(Long.MAX_VALUE),
                MathExpressionParser.parseLongClamped("9223372036854775800 + 7", Long.MIN_VALUE, Long.MAX_VALUE)
        );
        assertEquals(
                OptionalLong.of(1L << 62),
                MathExpressionParser.parseLongClamped("2 ^ 62", Long.MIN_VALUE, Long.MAX_VALUE)
        );
        // Oversized valid results clamp smoothly instead of failing Long.parseLong
        assertEquals(
                OptionalLong.of(1_000L),
                MathExpressionParser.parseLongClamped("999999t", 0L, 1_000L)
        );
        assertEquals(
                OptionalLong.of(Long.MAX_VALUE),
                MathExpressionParser.parseLongClamped("100x", Long.MIN_VALUE, Long.MAX_VALUE)
        );

        // Division by zero & DoS guards must return empty instantaneously
        assertTimeoutPreemptively(Duration.ofMillis(200), () -> {
            assertTrue(MathExpressionParser.parseDecimal("10 / 0").isEmpty());
            assertTrue(MathExpressionParser.parseDecimal("10 % 0").isEmpty());
            assertTrue(MathExpressionParser.parseDecimal("9 ^ 999999999").isEmpty());
            assertTrue(MathExpressionParser.parseDecimal("1e99999 + 1").isEmpty());
            assertTrue(MathExpressionParser.parseDecimal("1 ^ 999999999").isPresent());
            assertTrue(MathExpressionParser.parseDecimal("(".repeat(80) + "1" + ")".repeat(80)).isEmpty());
        });
    }

    @Test
    void numberFieldAllowsTypingFormulasInNonNegativeRangeAndAvoidsDuplicateBlurCommit() {
        AtomicLong value = new AtomicLong(16L);
        AtomicInteger commitCount = new AtomicInteger(0);

        NumberField field = ETUI.longField(value::get, v -> {
            value.set(v);
            commitCount.incrementAndGet();
        }).range(0L, 64L).step(4L);

        UIRoot root = new UIRoot(ETUI.column(field));
        root.resize(140, 40);
        root.layoutIfNeeded();

        // Non-negative field still lets user type '-', '.', operators, and unit letters, while blocking 'b' or 'z'
        root.setFocused(field);
        field.selectAll();
        typeString(root, "64 - 1.5 * 10zb");
        assertEquals("64 - 1.5 * 10", field.textState().peek());

        // Enter evaluates 64 - 15 = 49, normalizes text, and commits once
        root.onKeyDown(KEY_ENTER, 0, 0);
        assertEquals(49L, value.get());
        assertEquals("49", field.textState().peek());
        assertEquals(1, commitCount.get());

        // Blurring right after Enter must NOT trigger a second commit
        root.setFocused(null);
        assertEquals(1, commitCount.get());

        // Incomplete scientific notation '1e' on blur restores authoritative value (49) without committing
        root.setFocused(field);
        field.selectAll();
        typeString(root, "1e");
        root.setFocused(null);
        assertEquals(49L, value.get());
        assertEquals("49", field.textState().peek());
        assertEquals(1, commitCount.get());
    }

    @Test
    void numberFieldSupportsCustomUnitsSteppingFromExpressionAndModeToggles() {
        AtomicLong fluidMb = new AtomicLong(0L);
        AtomicInteger commits = new AtomicInteger(0);

        // Custom fluid field registering 'b' (1000 mB) and 'mb' (1 mB) alongside default 'k'/'m'
        NumberField fluidField = ETUI.longField(fluidMb::get, v -> {
            fluidMb.set(v);
            commits.incrementAndGet();
        }).range(0L, 10_000_000L)
          .step(100L)
          .unit("b", 1_000L)
          .unit("mb", 1L);

        UIRoot root = new UIRoot(ETUI.column(fluidField));
        root.resize(140, 40);
        root.layoutIfNeeded();

        // Longest-prefix matching distinguishes 'mb' (1) from 'm' (10^6) + 'b' (1000)
        root.setFocused(fluidField);
        fluidField.selectAll();
        typeString(root, "2b + 500mb");
        root.onKeyDown(KEY_ENTER, 0, 0);
        assertEquals(2_500L, fluidMb.get());
        assertEquals("2500", fluidField.textState().peek());
        assertEquals(1, commits.get());

        // Up-arrow stepping evaluates an unsubmitted expression draft ("3k" -> 3000 + 100 = 3100) and avoids double-commit on blur
        fluidField.selectAll();
        typeString(root, "3k");
        root.onKeyDown(KEY_UP, 0, 0);
        assertEquals(3_100L, fluidMb.get());
        assertEquals("3100", fluidField.textState().peek());
        assertEquals(2, commits.get());
        root.setFocused(null);
        assertEquals(2, commits.get());

        // Disabling both expressions and units restores strict plain-integer input filtering
        NumberField plainField = ETUI.intField(() -> 10, v -> {})
                .range(0, 100)
                .expressions(false)
                .units(false);
        UIRoot plainRoot = new UIRoot(ETUI.column(plainField));
        plainRoot.resize(120, 40);
        plainRoot.layoutIfNeeded();
        plainRoot.setFocused(plainField);
        plainField.selectAll();
        typeString(plainRoot, "2k+5-1");
        assertEquals("251", plainField.textState().peek());
        assertFalse(plainField.expressionsEnabled());
        assertFalse(plainField.unitsEnabled());
    }

    @Test
    void numberFieldHighlightsInvalidBorderForIncompleteOrOutOfRangeExpressionDraft() {
        List<Integer> borders = new ArrayList<>();
        IUICanvas borderSpyCanvas = new IUICanvas() {
            @Override public UITheme theme() { return UITheme.VANILLA; }
            @Override public void fillRect(int x, int y, int width, int height, int argb) {}
            @Override public void drawBorder(int x, int y, int width, int height, int argb) { borders.add(argb); }
            @Override public void drawTexture(TextureSpec spec, int x, int y, int width, int height, int tintArgb) {}
            @Override public void drawText(String text, int x, int y, int argb, boolean shadow) {}
            @Override public int measureTextWidth(String text) { return text.length() * 6; }
            @Override public int fontHeight() { return 9; }
            @Override public void pushScissor(Rect rect) {}
            @Override public void popScissor() {}
            @Override public void pushTranslate(int dx, int dy) {}
            @Override public void popTranslate() {}
        };

        int errColor = 0xFFCC2222;
        NumberField field = ETUI.intField(() -> 10, v -> {}).range(0, 100).invalidBorderColor(errColor);
        UIRoot root = new UIRoot(ETUI.column(field));
        root.resize(120, 40);
        root.layoutIfNeeded();

        root.setFocused(field);

        // Valid in-range expression ("2 * 25" = 50) -> no invalid border override
        field.textState().set("2 * 25");
        borders.clear();
        root.renderBase(borderSpyCanvas);
        assertFalse(borders.contains(errColor));

        // Incomplete expression ("2 * ") -> draws invalid border override
        field.textState().set("2 * ");
        borders.clear();
        root.renderBase(borderSpyCanvas);
        assertTrue(borders.contains(errColor));

        // Valid syntax but out-of-range ("1k" = 1000 > 100) -> draws invalid border override
        field.textState().set("1k");
        borders.clear();
        root.renderBase(borderSpyCanvas);
        assertTrue(borders.contains(errColor));
    }
}
