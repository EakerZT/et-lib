package xyz.eaker.etlib.api.ui;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * Type-safe capability/data key for sharing per-instance local objects between
 * {@link ETUIContext} (during {@code buildUI(ctx)}) and {@link ETMenu} (at runtime).
 *
 * <p>Values bound to an {@code ETMenuKey} live strictly on the local logical side of a single
 * {@link ETMenu} instance and are never automatically serialized, synchronized, or persisted.
 *
 * @param <T> type of the bound instance data
 */
public final class ETMenuKey<T> {

    private final Identifier id;
    private final Class<T> type;

    private ETMenuKey(Identifier id, Class<T> type) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
        if (type.isPrimitive()) {
            throw new IllegalArgumentException(
                    "ETMenuKey '" + id + "' cannot use primitive type '" + type.getName()
                            + "'; use its boxed reference type instead");
        }
    }

    /**
     * Creates a new distinct {@link ETMenuKey} identified by {@code id} and runtime {@code type}.
     */
    public static <T> ETMenuKey<T> create(Identifier id, Class<T> type) {
        return new ETMenuKey<>(id, type);
    }

    public Identifier id() {
        return id;
    }

    public Class<T> type() {
        return type;
    }

    @Override
    public String toString() {
        return "ETMenuKey[" + id + ", " + type.getName() + "]";
    }
}
