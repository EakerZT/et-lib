package xyz.eaker.etlib.api.ui;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import xyz.eaker.etlib.ui.neoforge.ETDynamicMenu;

/**
 * Deferred handle to a registered dynamic {@link MenuType} returned by {@link ETMenus#register}.
 *
 * @param <M> concrete {@link ETDynamicMenu} subclass associated with this registration
 */
public final class ETMenuHandle<M extends ETDynamicMenu> implements Supplier<MenuType<M>> {

    private final Identifier id;
    private volatile MenuType<M> menuType;

    ETMenuHandle(Identifier id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public Identifier id() {
        return id;
    }

    public boolean isBound() {
        return menuType != null;
    }

    void bind(MenuType<M> type) {
        this.menuType = Objects.requireNonNull(type, "menuType");
    }

    @Override
    public MenuType<M> get() {
        MenuType<M> resolved = this.menuType;
        if (resolved == null) {
            throw new IllegalStateException(
                    "Dynamic MenuType '" + id + "' is not bound yet (Registries.MENU registration has not run)");
        }
        return resolved;
    }

    @Override
    public String toString() {
        return "ETMenuHandle[" + id + ", bound=" + isBound() + "]";
    }
}
