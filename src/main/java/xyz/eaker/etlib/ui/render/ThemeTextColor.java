package xyz.eaker.etlib.ui.render;

/**
 * Semantic theme-aware text color roles that automatically adapt between light and dark {@link UITheme}s.
 * Prefer using these roles (via {@link xyz.eaker.etlib.ui.widget.Label#color(ThemeTextColor)} or
 * {@link UITheme#textColor(ThemeTextColor)}) instead of hardcoding ARGB hex constants.
 */
public enum ThemeTextColor {
    /** Default high-contrast body & title text on standard panels. */
    PRIMARY,
    /** Secondary / subtitle / inactive list item text. */
    SECONDARY,
    /** Muted / disabled / hint text. */
    MUTED,
    /** Theme accent text (active nav item, highlighted values, links). */
    ACCENT,
    /** Positive / active / running status text. */
    SUCCESS,
    /** Warning / pending / attention text. */
    WARNING,
    /** Error / danger / invalid text. */
    DANGER,
    /** High-contrast foreground text placed over solid accent/selected fills. */
    ON_ACCENT,
    /** Light text placed on always-dark display surfaces (e.g. DisplayPanel / Input). */
    ON_DARK
}
