package xyz.eaker.etlib.ui.widget;

import xyz.eaker.etlib.ui.core.IUIEvent;
import xyz.eaker.etlib.ui.core.MathExpressionParser;
import xyz.eaker.etlib.ui.core.State;
import xyz.eaker.etlib.ui.sync.SyncValue;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/**
 * {@link TextField} specialized for {@code int}/{@code long} numeric values (optionally bound
 * directly to a {@link SyncValue}), with built-in GTNH-style math expression evaluation and unit
 * shorthand suffixes enabled by default.
 *
 * <p>Features:
 * <ul>
 *   <li>Arithmetic expressions ({@code +}, {@code -}, {@code *}, {@code /}, {@code %}, {@code ^},
 *       parentheses, scientific notation {@code 1.5e6}, underscore grouping {@code 1_000}) with
 *       full {@code long} precision and truncation toward zero.</li>
 *   <li>Case-insensitive decimal unit suffixes by default: {@code k} (10³), {@code m} (10⁶),
 *       {@code g} (10⁹), {@code t} (10¹²), {@code p} (10¹⁵), {@code x} (10¹⁸), plus per-field
 *       custom unit extensions via {@link #unit(String, long)} (e.g. {@code s=64}, {@code b=1000}).</li>
 *   <li>Preserves user draft text while focused so periodic server syncs do not overwrite in-progress
 *       edits, validates/clamps to {@code [min, max]} on Enter or normal blur, restores the
 *       authoritative value on Escape or invalid input, and supports Up/Down/wheel stepping.</li>
 * </ul>
 */
public class NumberField extends TextField {

    private static final int KEY_DOWN = 264;
    private static final int KEY_UP = 265;

    private final LongSupplier valueGetter;
    private final LongConsumer valueCommitter;
    private long minValue;
    private long maxValue;
    private long step = 1L;
    private boolean wheelStep = true;
    private int invalidBorderColor = 0xFFFF5555;

    private boolean expressionsEnabled = true;
    private boolean unitsEnabled = true;
    private Map<String, BigDecimal> customUnitTable;
    private MathExpressionParser cachedParser = MathExpressionParser.DEFAULT;

    public NumberField(LongSupplier valueGetter, LongConsumer valueCommitter, long minValue, long maxValue) {
        super(State.of(Long.toString(Objects.requireNonNull(valueGetter, "valueGetter").getAsLong())));
        this.valueGetter = valueGetter;
        this.valueCommitter = Objects.requireNonNull(valueCommitter, "valueCommitter");
        this.minValue = Math.min(minValue, maxValue);
        this.maxValue = Math.max(minValue, maxValue);

        clearOnRightClick(false);
        maxLength(64);
        validator(this::isEditableDraft);
        borderColor(() -> isCurrentDraftValidValue() ? null : invalidBorderColor);
        submitOnBlur(true);
        onSubmit(this::commitDraft);
        onBlur(text -> {
            if (!isParsedInRange(text)) {
                syncFromSource();
            }
        });
        onCancel(this::syncFromSource);
    }

    public static NumberField ofInt(SyncValue<Integer> syncValue) {
        Objects.requireNonNull(syncValue, "syncValue");
        NumberField field = new NumberField(
                () -> {
                    Integer v = syncValue.get();
                    return v != null ? v.longValue() : 0L;
                },
                v -> syncValue.requestChange((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v))),
                Integer.MIN_VALUE,
                Integer.MAX_VALUE
        );
        field.bindSyncState(syncValue.state());
        return field;
    }

    public static NumberField ofInt(IntSupplier getter, IntConsumer committer) {
        Objects.requireNonNull(getter, "getter");
        Objects.requireNonNull(committer, "committer");
        return new NumberField(
                getter::getAsInt,
                v -> committer.accept((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v))),
                Integer.MIN_VALUE,
                Integer.MAX_VALUE
        );
    }

    public static NumberField ofLong(SyncValue<Long> syncValue) {
        Objects.requireNonNull(syncValue, "syncValue");
        NumberField field = new NumberField(
                () -> {
                    Long v = syncValue.get();
                    return v != null ? v : 0L;
                },
                syncValue::requestChange,
                Long.MIN_VALUE,
                Long.MAX_VALUE
        );
        field.bindSyncState(syncValue.state());
        return field;
    }

    public static NumberField ofLong(LongSupplier getter, LongConsumer committer) {
        return new NumberField(getter, committer, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    public NumberField range(long min, long max) {
        this.minValue = Math.min(min, max);
        this.maxValue = Math.max(min, max);
        return this;
    }

    public NumberField step(long step) {
        this.step = Math.max(1L, step);
        return this;
    }

    public NumberField wheelStep(boolean enabled) {
        this.wheelStep = enabled;
        return this;
    }

    public NumberField invalidBorderColor(int argb) {
        this.invalidBorderColor = argb;
        return this;
    }

    /**
     * Enables or disables arithmetic operators ({@code + - * / % ^ ( )} and scientific notation).
     * Enabled by default.
     */
    public NumberField expressions(boolean enabled) {
        if (this.expressionsEnabled != enabled) {
            this.expressionsEnabled = enabled;
            rebuildParser();
        }
        return this;
    }

    public boolean expressionsEnabled() {
        return expressionsEnabled;
    }

    /**
     * Enables or disables unit shorthand suffixes ({@code k/m/g/t/p/x} plus any custom units added via
     * {@link #unit(String, long)}). Enabled by default.
     */
    public NumberField units(boolean enabled) {
        if (this.unitsEnabled != enabled) {
            this.unitsEnabled = enabled;
            rebuildParser();
        }
        return this;
    }

    public boolean unitsEnabled() {
        return unitsEnabled;
    }

    /**
     * Registers or overrides a case-insensitive unit suffix on this field (e.g. {@code .unit("s", 64)}
     * for item stacks or {@code .unit("b", 1000)} for fluid buckets).
     */
    public NumberField unit(String symbol, long multiplier) {
        return unit(symbol, BigDecimal.valueOf(multiplier));
    }

    /**
     * Registers or overrides a case-insensitive unit suffix with an exact {@link BigDecimal} multiplier.
     */
    public NumberField unit(String symbol, BigDecimal multiplier) {
        Objects.requireNonNull(multiplier, "multiplier");
        ensureCustomUnitTable().put(symbol, multiplier);
        this.unitsEnabled = true;
        rebuildParser();
        return this;
    }

    /**
     * Removes a single unit suffix (case-insensitive) from this field's unit table.
     */
    public NumberField withoutUnit(String symbol) {
        if (symbol != null) {
            Map<String, BigDecimal> table = ensureCustomUnitTable();
            String target = symbol.trim();
            table.keySet().removeIf(k -> k.equalsIgnoreCase(target));
            rebuildParser();
        }
        return this;
    }

    /**
     * Removes all unit suffixes from this field (can be followed by {@link #unit(String, long)} to
     * define an exclusively custom unit set).
     */
    public NumberField clearUnits() {
        this.customUnitTable = new LinkedHashMap<>();
        rebuildParser();
        return this;
    }

    /**
     * Returns the active {@link MathExpressionParser} configured for this field.
     */
    public MathExpressionParser parser() {
        return cachedParser;
    }

    /**
     * Evaluates the current text buffer, truncating toward zero and clamping to {@code [minValue, maxValue]},
     * without mutating state or committing.
     */
    public OptionalLong evaluateDraft() {
        Optional<BigDecimal> truncated = tryEvaluateTruncated(textState().peek());
        return truncated.map(bd -> OptionalLong.of(clampToLong(bd))).orElseGet(OptionalLong::empty);
    }

    public long minValue() {
        return minValue;
    }

    public long maxValue() {
        return maxValue;
    }

    public long step() {
        return step;
    }

    /**
     * Pulls the latest external value into the text buffer (skipped while focused unless called explicitly).
     */
    public void syncFromSource() {
        textState().set(Long.toString(clamp(valueGetter.getAsLong())));
        moveCaretToEnd();
    }

    private Map<String, BigDecimal> ensureCustomUnitTable() {
        if (this.customUnitTable == null) {
            this.customUnitTable = new LinkedHashMap<>(MathExpressionParser.defaultUnits());
        }
        return this.customUnitTable;
    }

    private void rebuildParser() {
        if (expressionsEnabled && unitsEnabled && customUnitTable == null) {
            this.cachedParser = MathExpressionParser.DEFAULT;
            return;
        }
        if (expressionsEnabled && !unitsEnabled) {
            this.cachedParser = MathExpressionParser.NO_UNITS;
            return;
        }
        MathExpressionParser.Builder builder = MathExpressionParser.builder()
                .allowOperators(expressionsEnabled);
        if (unitsEnabled) {
            if (customUnitTable != null) {
                builder.units(customUnitTable);
            } else {
                builder.defaultUnits();
            }
        }
        this.cachedParser = builder.build();
    }

    private void bindSyncState(State<?> sourceState) {
        bindLifecycle(() -> sourceState.subscribe(ignored -> {
            if (!isFocused()) {
                syncFromSource();
            }
        }));
    }

    private boolean isFocused() {
        return root != null && root.focusedElement() == this;
    }

    private boolean isEditableDraft(String s) {
        if (s == null || s.isEmpty()) {
            return true;
        }
        if (!expressionsEnabled && !unitsEnabled) {
            return minValue < 0 ? s.matches("-?\\d*") : s.matches("\\d*");
        }
        MathExpressionParser active = this.cachedParser;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!expressionsEnabled && minValue >= 0 && (c == '-' || c == '+')) {
                return false;
            }
            if (!active.isAllowedDraftChar(c)) {
                return false;
            }
        }
        return true;
    }

    private Optional<BigDecimal> tryEvaluateTruncated(String s) {
        if (s == null) {
            return Optional.empty();
        }
        if (!expressionsEnabled && !unitsEnabled) {
            String trimmed = s.trim();
            if (trimmed.isEmpty() || "-".equals(trimmed) || !trimmed.matches("-?\\d+")) {
                return Optional.empty();
            }
            try {
                return Optional.of(new BigDecimal(trimmed));
            } catch (NumberFormatException ex) {
                return Optional.empty();
            }
        }
        return cachedParser.evaluateTruncated(s);
    }

    private boolean isParsedInRange(String s) {
        Optional<BigDecimal> parsed = tryEvaluateTruncated(s);
        if (parsed.isEmpty()) {
            return false;
        }
        BigDecimal v = parsed.get();
        return v.compareTo(BigDecimal.valueOf(minValue)) >= 0
                && v.compareTo(BigDecimal.valueOf(maxValue)) <= 0;
    }

    private boolean isCurrentDraftValidValue() {
        return isParsedInRange(textState().peek());
    }

    private long clamp(long value) {
        return Math.max(minValue, Math.min(maxValue, value));
    }

    private long clampToLong(BigDecimal truncated) {
        BigDecimal minBd = BigDecimal.valueOf(minValue);
        if (truncated.compareTo(minBd) <= 0) {
            return minValue;
        }
        BigDecimal maxBd = BigDecimal.valueOf(maxValue);
        if (truncated.compareTo(maxBd) >= 0) {
            return maxValue;
        }
        return truncated.longValueExact();
    }

    private void commitDraft(String raw) {
        Optional<BigDecimal> parsed = tryEvaluateTruncated(raw);
        if (parsed.isEmpty()) {
            syncFromSource();
            return;
        }
        long clamped = clampToLong(parsed.get());
        textState().set(Long.toString(clamped));
        moveCaretToEnd();
        valueCommitter.accept(clamped);
    }

    private void adjustByStep(int direction, boolean shiftDown) {
        BigDecimal delta = BigDecimal.valueOf(step)
                .multiply(BigDecimal.valueOf((shiftDown ? 10L : 1L) * direction));
        BigDecimal base = tryEvaluateTruncated(textState().peek())
                .orElseGet(() -> BigDecimal.valueOf(valueGetter.getAsLong()));
        long next = clampToLong(base.add(delta));
        textState().set(Long.toString(next));
        moveCaretToEnd();
        markCurrentTextCommitted();
        valueCommitter.accept(next);
    }

    @Override
    public void onEvent(IUIEvent event) {
        if (isEffectivelyEnabled()) {
            if (event instanceof IUIEvent.KeyDown key && (key.keyCode() == KEY_UP || key.keyCode() == KEY_DOWN)) {
                adjustByStep(key.keyCode() == KEY_UP ? 1 : -1, key.isShiftDown());
                key.consume();
                return;
            }
            if (event instanceof IUIEvent.MouseScroll scroll && wheelStep) {
                int dir = scroll.deltaY() > 0 ? 1 : (scroll.deltaY() < 0 ? -1 : 0);
                if (dir != 0) {
                    adjustByStep(dir, scroll.isShiftDown());
                    scroll.consume();
                    return;
                }
            }
        }
        super.onEvent(event);
        if (event instanceof IUIEvent.FocusLost lost
                && (!isSubmitOnBlur() || lost.reason() == IUIEvent.FocusLostReason.DISPOSE)) {
            syncFromSource();
        }
    }
}
