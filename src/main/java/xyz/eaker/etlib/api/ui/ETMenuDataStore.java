package xyz.eaker.etlib.api.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * Thread-safe per-menu storage backing {@link ETMenu#get(ETMenuKey)} and
 * {@link ETUIContext#set(ETMenuKey, Object)}.
 */
final class ETMenuDataStore implements ETUIContext.IMenuDataAccess {

    private final Map<ETMenuKey<?>, Object> values = new HashMap<>();
    private final Map<Identifier, ETMenuKey<?>> boundIds = new HashMap<>();

    @Override
    public synchronized <T> void set(ETMenuKey<T> key, T value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (!key.type().isInstance(value)) {
            throw new IllegalArgumentException(
                    "Invalid value type for ETMenuKey '" + key.id() + "': expected "
                            + key.type().getName() + ", got " + value.getClass().getName());
        }
        if (values.containsKey(key) || boundIds.containsKey(key.id())) {
            throw new IllegalStateException(
                    "Duplicate ETMenuKey binding for '" + key.id() + "' on the same menu instance");
        }
        boundIds.put(key.id(), key);
        values.put(key, value);
    }

    @Override
    public synchronized <T> Optional<T> get(ETMenuKey<T> key) {
        Objects.requireNonNull(key, "key");
        Object raw = values.get(key);
        return raw != null ? Optional.of(key.type().cast(raw)) : Optional.empty();
    }
}
