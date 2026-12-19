package xyz.eaker.etlib.api.ui;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import xyz.eaker.etlib.ui.neoforge.ETDynamicMenu;
import xyz.eaker.etlib.ui.neoforge.ETDynamicScreen;

/**
 * Central registry and opener for {@link ETUIFactory} instances hosted by ETLib's built-in
 * {@link ETDynamicMenu} ({@code etlib:dynamic_ui}) or custom downstream {@link ETDynamicMenu}
 * subclasses registered via {@link ETMenus#register} and rendered by {@link ETDynamicScreen}.
 *
 * <p>{@link ETBlockEntityUIFactory#INSTANCE} is registered automatically. Downstream mods
 * can register custom factories (such as a {@code MachineUIFactory}) via
 * {@link #registerFactory(ETUIFactory)}.
 */
public final class ETUIManager {

    private static final Map<Identifier, ETUIFactory<?>> FACTORIES = new ConcurrentHashMap<>();

    static {
        registerFactory(ETBlockEntityUIFactory.INSTANCE);
    }

    private ETUIManager() {}

    /**
     * Registers a custom {@link ETUIFactory}. Must be called on both server and client
     * (e.g. during mod initialization) before opening any UI with that factory.
     */
    public static <D, F extends ETUIFactory<D>> F registerFactory(F factory) {
        Objects.requireNonNull(factory, "factory");
        ETUIFactory<?> existing = FACTORIES.putIfAbsent(factory.id(), factory);
        if (existing != null && existing != factory) {
            throw new IllegalArgumentException("Duplicate ETUIFactory id: " + factory.id());
        }
        return factory;
    }

    public static ETUIFactory<?> factory(Identifier id) {
        return id != null ? FACTORIES.get(id) : null;
    }

    public static Collection<ETUIFactory<?>> factories() {
        return Collections.unmodifiableCollection(FACTORIES.values());
    }

    /**
     * Removes a registered factory (primarily intended for tests).
     */
    public static void unregisterFactory(Identifier id) {
        if (id != null) {
            FACTORIES.remove(id);
        }
    }

    /**
     * Opens a dynamic UI on the server using ETLib's default {@code etlib:dynamic_ui} menu.
     */
    public static <D> void open(ETUIFactory<D> factory, ServerPlayer player, D data) {
        open(ETMenus.DEFAULT_DYNAMIC_MENU_ID, factory, player, data);
    }

    /**
     * Convenience overload safe to call on either logical side using ETLib's default
     * {@code etlib:dynamic_ui} menu: opens on the server and safely no-ops on the client.
     */
    public static <D> boolean open(ETUIFactory<D> factory, Player player, D data) {
        return open(ETMenus.DEFAULT_DYNAMIC_MENU_ID, factory, player, data);
    }

    /**
     * Opens a dynamic UI on the server using the custom dynamic menu registered under {@code menuId}
     * together with {@code factory} and {@code data}.
     *
     * <p>Note that {@code menuId} (selecting the {@code MenuType}, concrete {@link ETDynamicMenu}
     * subclass, and client screen) is distinct from {@code factory.id()} (selecting locator data
     * serialization and {@link IETUIBaseHolder} resolution).
     */
    public static <D> void open(Identifier menuId, ETUIFactory<D> factory, ServerPlayer player, D data) {
        Objects.requireNonNull(player, "player");
        ETMenus.RegistrationEntry<?> entry = validateOpenRequest(menuId, factory, data);

        Component title = factory.title(data);
        if (title == null) {
            title = Component.empty();
        }
        SimpleMenuProvider provider = new SimpleMenuProvider(
                (containerId, playerInventory, p) -> entry.createServerMenu(containerId, playerInventory, factory, data),
                title
        );
        player.openMenu(provider, buf -> writeOpenPayload(factory, data, buf));
    }

    /**
     * Convenience overload safe to call on either logical side using the custom dynamic menu
     * registered under {@code menuId}: opens on the server and safely no-ops on the client.
     */
    public static <D> boolean open(Identifier menuId, ETUIFactory<D> factory, Player player, D data) {
        Objects.requireNonNull(menuId, "menuId");
        Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(data, "data");
        if (player instanceof ServerPlayer serverPlayer) {
            open(menuId, factory, serverPlayer, data);
            return true;
        }
        return false;
    }

    /**
     * Opens a dynamic UI on the server using the custom dynamic menu referenced by {@code menuHandle}
     * together with {@code factory} and {@code data}.
     */
    public static <M extends ETDynamicMenu, D> void open(
            ETMenuHandle<M> menuHandle,
            ETUIFactory<D> factory,
            ServerPlayer player,
            D data
    ) {
        Objects.requireNonNull(menuHandle, "menuHandle");
        if (ETMenus.handle(menuHandle.id()) != menuHandle) {
            throw new IllegalStateException(
                    "ETMenuHandle '" + menuHandle.id() + "' is not currently registered in ETMenus");
        }
        open(menuHandle.id(), factory, player, data);
    }

    /**
     * Convenience overload safe to call on either logical side using {@code menuHandle}:
     * opens on the server and safely no-ops on the client.
     */
    public static <M extends ETDynamicMenu, D> boolean open(
            ETMenuHandle<M> menuHandle,
            ETUIFactory<D> factory,
            Player player,
            D data
    ) {
        Objects.requireNonNull(menuHandle, "menuHandle");
        Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(data, "data");
        if (player instanceof ServerPlayer serverPlayer) {
            open(menuHandle, factory, serverPlayer, data);
            return true;
        }
        return false;
    }

    /**
     * Validates {@code menuId}, {@code factory} registration, {@code MenuType} binding, and
     * server-side {@link IETUIBaseHolder} resolution prior to opening a menu.
     */
    static <M extends ETDynamicMenu, D> ETMenus.RegistrationEntry<M> validateOpenRequest(
            Identifier menuId,
            ETUIFactory<D> factory,
            D data
    ) {
        Objects.requireNonNull(menuId, "menuId");
        Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(data, "data");

        ETMenus.RegistrationEntry<M> entry = ETMenus.requireEntry(menuId);
        // Fail fast before sending any packet if MenuType registration has not completed yet.
        entry.handle.get();

        ETUIFactory<?> registeredFactory = FACTORIES.get(factory.id());
        if (registeredFactory == null) {
            throw new IllegalStateException(
                    "ETUIFactory is not registered in ETUIManager: " + factory.id()
                            + " (while opening dynamic menu '" + menuId + "')");
        }
        if (registeredFactory != factory) {
            throw new IllegalArgumentException(
                    "ETUIFactory instance mismatch for id '" + factory.id()
                            + "' while opening dynamic menu '" + menuId + "'");
        }

        IETUIBaseHolder<D> holder = factory.resolveHolder(data);
        if (holder == null) {
            throw new IllegalArgumentException(
                    "Factory '" + factory.id() + "' could not resolve an IETUIBaseHolder while opening menu '"
                            + menuId + "' for data: " + data);
        }
        return entry;
    }

    /**
     * Encodes the dynamic open-menu payload ({@code factory.id()} followed by {@code factory.writeData}).
     */
    static <D> void writeOpenPayload(ETUIFactory<D> factory, D data, RegistryFriendlyByteBuf buf) {
        buf.writeIdentifier(factory.id());
        factory.writeData(data, buf);
    }

    /**
     * Package-private server-side menu creation helper exercising the exact same validation and
     * instantiation pipeline as {@link #open(Identifier, ETUIFactory, ServerPlayer, Object)}.
     */
    static <M extends ETDynamicMenu, D> M createValidatedServerMenu(
            Identifier menuId,
            int containerId,
            Inventory playerInventory,
            ETUIFactory<D> factory,
            D data
    ) {
        ETMenus.RegistrationEntry<M> entry = validateOpenRequest(menuId, factory, data);
        return entry.createServerMenu(containerId, playerInventory, factory, data);
    }
}
