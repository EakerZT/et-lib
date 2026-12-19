package xyz.eaker.etlib.ui.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Zero-dependency recursive-descent mathematical expression and unit-shorthand parser for numeric UI inputs,
 * modeled after GTNH's {@code MathExpressionParser} and ModularUI2 while preserving full 64-bit {@code long}
 * precision via {@link BigDecimal} ({@link MathContext#DECIMAL128}).
 *
 * <h2>Supported Syntax</h2>
 * <ul>
 *   <li>Numbers: integers ({@code 64}), underscore-grouped numbers ({@code 1_000_000}), decimals ({@code 1.5}, {@code .5}),
 *       and scientific notation ({@code 1e6}, {@code 2.5E-2}, {@code 1e+4}).</li>
 *   <li>Unit suffixes (case-insensitive by default, attachable to numbers or parenthesized groups, chainable):
 *       {@code k} (10³), {@code m} (10⁶), {@code g} (10⁹), {@code t} (10¹²), {@code p} (10¹⁵), {@code x} (10¹⁸).
 *       {@code b} is intentionally omitted by default to avoid ambiguity with fluid buckets ({@code 1000 mB}),
 *       and standalone {@code e} is omitted so incomplete scientific notation ({@code 1e}) is rejected rather than
 *       accidentally committing 10¹⁸ on focus loss.</li>
 *   <li>Operators: {@code +}, {@code -} (binary &amp; unary), {@code *}, {@code /}, {@code %} (modulo),
 *       {@code ^} (right-associative exponentiation), parentheses {@code (...)}, and implicit multiplication
 *       before {@code '('} (e.g. {@code 2(3 + 4)}, {@code (1 + 2)(3 + 4)}).</li>
 * </ul>
 */
public final class MathExpressionParser {

    private static final MathContext MC = MathContext.DECIMAL128;
    /**
     * Guards {@link BigDecimal#add}/{@link BigDecimal#subtract} against extreme scale alignment allocations
     * (e.g. {@code 1e99999999 + 1}) and bounds intermediate values well beyond {@code Long.MAX_VALUE} (~9.22e18).
     */
    private static final int MAX_SAFE_MAGNITUDE = 128;
    private static final int MAX_INTEGER_EXPONENT = 1000;
    private static final int MAX_RECURSION_DEPTH = 64;

    private static final Map<String, BigDecimal> DEFAULT_UNIT_MAP;

    static {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        map.put("k", BigDecimal.TEN.pow(3));
        map.put("m", BigDecimal.TEN.pow(6));
        map.put("g", BigDecimal.TEN.pow(9));
        map.put("t", BigDecimal.TEN.pow(12));
        map.put("p", BigDecimal.TEN.pow(15));
        map.put("x", BigDecimal.TEN.pow(18));
        DEFAULT_UNIT_MAP = Collections.unmodifiableMap(map);
    }

    /** Default parser with expressions and {@code k/m/g/t/p/x} decimal suffixes enabled. */
    public static final MathExpressionParser DEFAULT = builder().defaultUnits().build();

    /** Expression parser with arithmetic operators enabled and no unit suffixes. */
    public static final MathExpressionParser NO_UNITS = builder().build();

    private final Map<String, BigDecimal> units;
    private final boolean allowOperators;
    private final int maxUnitLength;

    private MathExpressionParser(Map<String, BigDecimal> units, boolean allowOperators) {
        Map<String, BigDecimal> copy = new LinkedHashMap<>(units.size());
        int maxLen = 0;
        for (Map.Entry<String, BigDecimal> entry : units.entrySet()) {
            String key = normalizeUnitSymbol(entry.getKey());
            BigDecimal factor = Objects.requireNonNull(entry.getValue(), "unit multiplier");
            checkMagnitudeStatic(factor);
            copy.put(key, factor);
            if (key.length() > maxLen) {
                maxLen = key.length();
            }
        }
        this.units = Collections.unmodifiableMap(copy);
        this.allowOperators = allowOperators;
        this.maxUnitLength = maxLen;
    }

    public static Map<String, BigDecimal> defaultUnits() {
        return DEFAULT_UNIT_MAP;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return new Builder().allowOperators(this.allowOperators).units(this.units);
    }

    public Map<String, BigDecimal> units() {
        return units;
    }

    public boolean allowOperators() {
        return allowOperators;
    }

    /**
     * Evaluates {@code expression} using {@link #DEFAULT}.
     */
    public static Optional<BigDecimal> parseDecimal(String expression) {
        return DEFAULT.evaluate(expression);
    }

    /**
     * Evaluates {@code expression} using {@link #DEFAULT}, truncates toward zero, and clamps to {@code [min, max]}.
     */
    public static OptionalLong parseLongClamped(String expression, long min, long max) {
        return DEFAULT.evaluateTruncatedClamped(expression, min, max);
    }

    /**
     * Evaluates the expression into a {@link BigDecimal}, returning {@link Optional#empty()} if blank,
     * syntactically invalid, dividing by zero, or exceeding safe magnitude limits.
     */
    public Optional<BigDecimal> evaluate(String expression) {
        if (expression == null) {
            return Optional.empty();
        }
        String trimmed = expression.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        try {
            Cursor cursor = new Cursor(trimmed);
            BigDecimal value = allowOperators ? cursor.parseExpression(0) : cursor.parseSignedSingleQuantity();
            cursor.skipWhitespace();
            if (!cursor.isAtEnd()) {
                return Optional.empty();
            }
            checkMagnitudeStatic(value);
            return Optional.of(value);
        } catch (EvalFailureException | ArithmeticException ex) {
            return Optional.empty();
        }
    }

    /**
     * Evaluates the expression and truncates any fractional remainder toward zero ({@link RoundingMode#DOWN}),
     * matching GTNH's integer cast behavior while retaining arbitrary integer range before clamping.
     */
    public Optional<BigDecimal> evaluateTruncated(String expression) {
        return evaluate(expression).map(v -> v.setScale(0, RoundingMode.DOWN));
    }

    /**
     * Evaluates the expression, truncates toward zero, and clamps the integer result to {@code [min, max]}.
     */
    public OptionalLong evaluateTruncatedClamped(String expression, long min, long max) {
        long lo = Math.min(min, max);
        long hi = Math.max(min, max);
        Optional<BigDecimal> truncatedOpt = evaluateTruncated(expression);
        if (truncatedOpt.isEmpty()) {
            return OptionalLong.empty();
        }
        BigDecimal truncated = truncatedOpt.get();
        BigDecimal minBd = BigDecimal.valueOf(lo);
        BigDecimal maxBd = BigDecimal.valueOf(hi);
        if (truncated.compareTo(minBd) <= 0) {
            return OptionalLong.of(lo);
        }
        if (truncated.compareTo(maxBd) >= 0) {
            return OptionalLong.of(hi);
        }
        return OptionalLong.of(truncated.longValueExact());
    }

    /**
     * Returns whether {@code ch} can appear in an in-progress draft for this parser configuration.
     */
    public boolean isAllowedDraftChar(char ch) {
        if ((ch >= '0' && ch <= '9') || ch == '.' || ch == '_' || ch == '-' || ch == '+' || Character.isWhitespace(ch)) {
            return true;
        }
        if (allowOperators && (ch == '*' || ch == '/' || ch == '%' || ch == '^' || ch == '(' || ch == ')' || ch == 'e' || ch == 'E')) {
            return true;
        }
        if (!units.isEmpty()) {
            char lower = Character.toLowerCase(ch);
            for (String key : units.keySet()) {
                if (key.indexOf(lower) >= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    static String normalizeUnitSymbol(String symbol) {
        if (symbol == null) {
            throw new IllegalArgumentException("Unit symbol must not be null");
        }
        String clean = symbol.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Unit symbol must not be empty");
        }
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if ((c >= '0' && c <= '9')
                    || Character.isWhitespace(c)
                    || c == '+' || c == '-' || c == '*' || c == '/' || c == '%' || c == '^'
                    || c == '(' || c == ')' || c == '.' || c == '_') {
                throw new IllegalArgumentException("Unit symbol contains reserved syntax character: " + symbol);
            }
        }
        return clean;
    }

    private static void checkMagnitudeStatic(BigDecimal value) {
        if (value.signum() == 0) {
            return;
        }
        long orderOfMagnitude = (long) value.precision() - (long) value.scale() - 1L;
        if (Math.abs(orderOfMagnitude) > MAX_SAFE_MAGNITUDE) {
            throw EvalFailureException.INSTANCE;
        }
    }

    private static BigDecimal computePower(BigDecimal base, BigDecimal exp) {
        BigDecimal strippedExp = exp.stripTrailingZeros();
        if (strippedExp.scale() <= 0) {
            // Exact integer exponent
            if (strippedExp.signum() == 0) {
                return BigDecimal.ONE;
            }
            if (base.compareTo(BigDecimal.ONE) == 0) {
                return BigDecimal.ONE;
            }
            if (base.compareTo(BigDecimal.ONE.negate()) == 0) {
                boolean odd = strippedExp.abs().remainder(BigDecimal.valueOf(2)).signum() != 0;
                return odd ? BigDecimal.ONE.negate() : BigDecimal.ONE;
            }
            if (base.signum() == 0) {
                if (strippedExp.signum() < 0) {
                    throw EvalFailureException.INSTANCE;
                }
                return BigDecimal.ZERO;
            }
            int n;
            try {
                n = strippedExp.intValueExact();
            } catch (ArithmeticException overflow) {
                throw EvalFailureException.INSTANCE;
            }
            if (Math.abs(n) > MAX_INTEGER_EXPONENT) {
                throw EvalFailureException.INSTANCE;
            }
            double approxLog10 = Math.abs(n) * Math.abs(Math.log10(Math.abs(base.doubleValue())));
            if (Double.isInfinite(approxLog10) || approxLog10 > MAX_SAFE_MAGNITUDE) {
                throw EvalFailureException.INSTANCE;
            }
            BigDecimal result = base.pow(n, MC);
            checkMagnitudeStatic(result);
            return result;
        }

        // Fractional exponent (e.g. 16 ^ 0.5)
        if (base.signum() < 0) {
            throw EvalFailureException.INSTANCE;
        }
        double d = Math.pow(base.doubleValue(), exp.doubleValue());
        if (!Double.isFinite(d)) {
            throw EvalFailureException.INSTANCE;
        }
        BigDecimal result = BigDecimal.valueOf(d);
        checkMagnitudeStatic(result);
        return result;
    }

    private final class Cursor {
        private final String src;
        private final int len;
        private int pos = 0;

        Cursor(String src) {
            this.src = src;
            this.len = src.length();
        }

        boolean isAtEnd() {
            return pos >= len;
        }

        void skipWhitespace() {
            while (pos < len && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        BigDecimal parseSignedSingleQuantity() {
            skipWhitespace();
            int sign = 1;
            while (pos < len && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                if (src.charAt(pos) == '-') {
                    sign = -sign;
                }
                pos++;
                skipWhitespace();
            }
            BigDecimal val = parseNumberLiteral();
            val = applyUnitSuffixes(val);
            return sign < 0 ? val.negate() : val;
        }

        BigDecimal parseExpression(int depth) {
            if (depth > MAX_RECURSION_DEPTH) {
                throw EvalFailureException.INSTANCE;
            }
            BigDecimal value = parseTerm(depth);
            while (true) {
                skipWhitespace();
                if (pos >= len) {
                    break;
                }
                char c = src.charAt(pos);
                if (c == '+') {
                    pos++;
                    BigDecimal rhs = parseTerm(depth);
                    value = value.add(rhs, MC);
                    checkMagnitudeStatic(value);
                } else if (c == '-') {
                    pos++;
                    BigDecimal rhs = parseTerm(depth);
                    value = value.subtract(rhs, MC);
                    checkMagnitudeStatic(value);
                } else {
                    break;
                }
            }
            return value;
        }

        BigDecimal parseTerm(int depth) {
            BigDecimal value = parseUnary(depth);
            while (true) {
                skipWhitespace();
                if (pos >= len) {
                    break;
                }
                char c = src.charAt(pos);
                if (c == '*') {
                    pos++;
                    BigDecimal rhs = parseUnary(depth);
                    value = value.multiply(rhs, MC);
                    checkMagnitudeStatic(value);
                } else if (c == '/') {
                    pos++;
                    BigDecimal rhs = parseUnary(depth);
                    if (rhs.signum() == 0) {
                        throw EvalFailureException.INSTANCE;
                    }
                    value = value.divide(rhs, MC);
                    checkMagnitudeStatic(value);
                } else if (c == '%') {
                    pos++;
                    BigDecimal rhs = parseUnary(depth);
                    if (rhs.signum() == 0) {
                        throw EvalFailureException.INSTANCE;
                    }
                    value = value.remainder(rhs, MC);
                    checkMagnitudeStatic(value);
                } else if (c == '(') {
                    // Implicit multiplication: 2(3+4), 2k(3+4), (1+2)(3+4)
                    BigDecimal rhs = parsePower(depth);
                    value = value.multiply(rhs, MC);
                    checkMagnitudeStatic(value);
                } else {
                    break;
                }
            }
            return value;
        }

        BigDecimal parseUnary(int depth) {
            if (depth > MAX_RECURSION_DEPTH) {
                throw EvalFailureException.INSTANCE;
            }
            skipWhitespace();
            if (pos < len) {
                char c = src.charAt(pos);
                if (c == '+') {
                    pos++;
                    return parseUnary(depth + 1);
                }
                if (c == '-') {
                    pos++;
                    return parseUnary(depth + 1).negate();
                }
            }
            return parsePower(depth);
        }

        BigDecimal parsePower(int depth) {
            BigDecimal base = parsePostfix(depth);
            skipWhitespace();
            if (pos < len && src.charAt(pos) == '^') {
                pos++;
                BigDecimal exponent = parseUnary(depth + 1);
                return computePower(base, exponent);
            }
            return base;
        }

        BigDecimal parsePostfix(int depth) {
            BigDecimal primary = parsePrimary(depth);
            return applyUnitSuffixes(primary);
        }

        BigDecimal parsePrimary(int depth) {
            skipWhitespace();
            if (pos >= len) {
                throw EvalFailureException.INSTANCE;
            }
            char c = src.charAt(pos);
            if (allowOperators && c == '(') {
                pos++; // consume '('
                BigDecimal inner = parseExpression(depth + 1);
                skipWhitespace();
                if (pos >= len || src.charAt(pos) != ')') {
                    throw EvalFailureException.INSTANCE;
                }
                pos++; // consume ')'
                return inner;
            }
            return parseNumberLiteral();
        }

        BigDecimal parseNumberLiteral() {
            skipWhitespace();
            if (pos >= len) {
                throw EvalFailureException.INSTANCE;
            }
            StringBuilder sb = new StringBuilder(16);
            boolean hasDigits = false;
            boolean hasDot = false;
            boolean prevWasDigit = false;

            while (pos < len) {
                char c = src.charAt(pos);
                if (c >= '0' && c <= '9') {
                    sb.append(c);
                    hasDigits = true;
                    prevWasDigit = true;
                    pos++;
                } else if (c == '_') {
                    // Allow underscore only between digits (e.g. 1_000_000)
                    if (!prevWasDigit || pos + 1 >= len || src.charAt(pos + 1) < '0' || src.charAt(pos + 1) > '9') {
                        throw EvalFailureException.INSTANCE;
                    }
                    prevWasDigit = false;
                    pos++;
                } else if (c == '.' && !hasDot) {
                    sb.append('.');
                    hasDot = true;
                    prevWasDigit = false;
                    pos++;
                } else {
                    break;
                }
            }

            if (!hasDigits) {
                throw EvalFailureException.INSTANCE;
            }

            // Scientific notation: ('e' | 'E') ('+' | '-')? <digits>
            if (allowOperators && pos < len && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                int expPos = pos + 1;
                if (expPos < len && (src.charAt(expPos) == '+' || src.charAt(expPos) == '-')) {
                    expPos++;
                }
                if (expPos < len && src.charAt(expPos) >= '0' && src.charAt(expPos) <= '9') {
                    sb.append('E');
                    pos++; // consume 'e'/'E'
                    if (src.charAt(pos) == '+' || src.charAt(pos) == '-') {
                        sb.append(src.charAt(pos));
                        pos++;
                    }
                    int expDigits = 0;
                    while (pos < len && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                        sb.append(src.charAt(pos));
                        pos++;
                        expDigits++;
                        if (expDigits > 4) {
                            // Any exponent > 9999 exceeds MAX_SAFE_MAGNITUDE
                            throw EvalFailureException.INSTANCE;
                        }
                    }
                }
            }

            final BigDecimal number;
            try {
                number = new BigDecimal(sb.toString());
            } catch (NumberFormatException ex) {
                throw EvalFailureException.INSTANCE;
            }
            checkMagnitudeStatic(number);
            return number;
        }

        BigDecimal applyUnitSuffixes(BigDecimal value) {
            if (units.isEmpty() || maxUnitLength <= 0) {
                return value;
            }
            BigDecimal current = value;
            while (true) {
                int savedPos = pos;
                skipWhitespace();
                if (pos >= len) {
                    break;
                }
                String matchedKey = matchLongestUnitAt(pos);
                if (matchedKey == null) {
                    pos = savedPos;
                    break;
                }
                pos += matchedKey.length();
                BigDecimal factor = units.get(matchedKey);
                current = current.multiply(factor, MC);
                checkMagnitudeStatic(current);
            }
            return current;
        }

        private String matchLongestUnitAt(int start) {
            int maxTry = Math.min(maxUnitLength, len - start);
            for (int l = maxTry; l >= 1; l--) {
                String candidate = src.substring(start, start + l).toLowerCase(Locale.ROOT);
                if (units.containsKey(candidate)) {
                    return candidate;
                }
            }
            return null;
        }
    }

    public static final class Builder {
        private final Map<String, BigDecimal> units = new LinkedHashMap<>();
        private boolean allowOperators = true;

        private Builder() {}

        public Builder allowOperators(boolean allowOperators) {
            this.allowOperators = allowOperators;
            return this;
        }

        public Builder defaultUnits() {
            this.units.putAll(DEFAULT_UNIT_MAP);
            return this;
        }

        public Builder clearUnits() {
            this.units.clear();
            return this;
        }

        public Builder unit(String symbol, long multiplier) {
            return unit(symbol, BigDecimal.valueOf(multiplier));
        }

        public Builder unit(String symbol, BigDecimal multiplier) {
            this.units.put(normalizeUnitSymbol(symbol), Objects.requireNonNull(multiplier, "multiplier"));
            return this;
        }

        public Builder units(Map<String, BigDecimal> units) {
            if (units != null) {
                units.forEach(this::unit);
            }
            return this;
        }

        public Builder removeUnit(String symbol) {
            if (symbol != null) {
                this.units.remove(symbol.trim().toLowerCase(Locale.ROOT));
            }
            return this;
        }

        public MathExpressionParser build() {
            return new MathExpressionParser(this.units, this.allowOperators);
        }
    }

    private static final class EvalFailureException extends RuntimeException {
        static final EvalFailureException INSTANCE = new EvalFailureException();

        private EvalFailureException() {
            super(null, null, false, false);
        }
    }
}
