package xyz.eaker.etlib.api.ui;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.RegisterEvent;
import xyz.eaker.etlib.ui.neoforge.ETDynamicMenu;

/**
 * Registry for custom downstream {@link ETDynamicMenu} subclasses.
 *
 * <p>Downstream mods can register one (or more) concrete {@link ETDynamicMenu} subclasses under
 * their own mod namespace and {@link IEventBus} so third-party integrations keyed by concrete
 * Java menu class (such as recipe viewers) remain isolated per mod while reusing ETLib's dynamic
 * UI builder, slot routing, synchronization, and default screen.
 *
 * <p>This class deliberately contains zero {@code Dist.CLIENT} references and is safe to call
 * from common mod constructors on both dedicated servers and clients.
 */
public final class ETMenus {

    /**
     * Built-in default dynamic menu identifier ({@code etlib:dynamic_ui}).
     */
    public static final Identifier DEFAULT_DYNAMIC_MENU_ID =
            Identifier.fromNamespaceAndPath("etlib", "dynamic_ui");

    private static final Map<Identifier, RegistrationEntry<?>> ENTRIES = new ConcurrentHashMap<>();

    /**
     * Handle for ETLib's built-in {@code etlib:dynamic_ui} menu.
     */
    public static final ETMenuHandle<ETDynamicMenu> DEFAULT_DYNAMIC_MENU;

    static {
        RegistrationEntry<ETDynamicMenu> defaultEntry = new RegistrationEntry<>(
                DEFAULT_DYNAMIC_MENU_ID,
                ETDynamicMenu.DEFAULT_CONSTRUCTOR,
                true
        );
        ENTRIES.put(DEFAULT_DYNAMIC_MENU_ID, defaultEntry);
        DEFAULT_DYNAMIC_MENU = defaultEntry.handle;
    }

    private ETMenus() {}

    static final class RegistrationEntry<M extends ETDynamicMenu> {
        final Identifier id;
        final ETDynamicMenu.IConstructor<M> constructor;
        final boolean bindDefaultScreen;
        final ETMenuHandle<M> handle;

        RegistrationEntry(Identifier id, ETDynamicMenu.IConstructor<M> constructor, boolean bindDefaultScreen) {
            this.id = Objects.requireNonNull(id, "id");
            this.constructor = Objects.requireNonNull(constructor, "constructor");
            this.bindDefaultScreen = bindDefaultScreen;
            this.handle = new ETMenuHandle<>(id);
        }

        MenuType<M> createAndBindMenuType() {
            MenuType<M> type = IMenuTypeExtension.create(this::fromNetwork);
            handle.bind(type);
            return type;
        }

        <D> M createServerMenu(int containerId, Inventory playerInventory, ETUIFactory<D> factory, D data) {
            MenuType<M> menuType = handle.get();
            return ETDynamicMenu.instantiate(id, menuType, constructor, containerId, playerInventory, factory, data);
        }

        M fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
            Objects.requireNonNull(playerInventory, "playerInventory");
            if (buf == null || buf.readableBytes() <= 0) {
                throw new IllegalStateException(
                        "Missing ETUIFactory payload while decoding dynamic menu '" + id + "' on client");
            }
            Identifier factoryId = buf.readIdentifier();
            ETUIFactory<?> rawFactory = ETUIManager.factory(factoryId);
            if (rawFactory == null) {
                throw new IllegalStateException(
                        "Unknown ETUIFactory id '" + factoryId + "' received from server for dynamic menu '" + id + "'");
            }
            return decodeWithFactory(containerId, playerInventory, rawFactory, buf);
        }

        private <D> M decodeWithFactory(
                int containerId,
                Inventory playerInventory,
                ETUIFactory<D> factory,
                RegistryFriendlyByteBuf buf
        ) {
            D data = factory.readData(playerInventory.player, buf);
            if (data == null) {
                throw new IllegalStateException(
                        "ETUIFactory '" + factory.id() + "' decoded null data on client for dynamic menu '" + id + "'");
            }
            MenuType<M> menuType = handle.get();
            return ETDynamicMenu.instantiate(id, menuType, constructor, containerId, playerInventory, factory, data);
        }
    }

    /**
     * Registers a custom {@link ETDynamicMenu} subclass on {@code modBus} under {@code menuId},
     * automatically binding ETLib's generic {@code ETDynamicScreen} on the client.
     */
    public static <M extends ETDynamicMenu> ETMenuHandle<M> register(
            IEventBus modBus,
            Identifier menuId,
            ETDynamicMenu.IConstructor<M> constructor
    ) {
        return register(modBus, menuId, constructor, true);
    }

    /**
     * Registers a custom {@link ETDynamicMenu} subclass on {@code modBus} under {@code menuId},
     * optionally disabling automatic {@code ETDynamicScreen} binding when {@code bindDefaultScreen}
     * is {@code false} (so the downstream mod can bind a custom {@link ETContainerScreen} subclass).
     */
    public static <M extends ETDynamicMenu> ETMenuHandle<M> register(
            IEventBus modBus,
            Identifier menuId,
            ETDynamicMenu.IConstructor<M> constructor,
            boolean bindDefaultScreen
    ) {
        Objects.requireNonNull(modBus, "modBus");
        Objects.requireNonNull(menuId, "menuId");
        Objects.requireNonNull(constructor, "constructor");

        RegistrationEntry<M> entry = new RegistrationEntry<>(menuId, constructor, bindDefaultScreen);
        RegistrationEntry<?> existing = ENTRIES.putIfAbsent(menuId, entry);
        if (existing != null) {
            throw new IllegalArgumentException("Duplicate dynamic menu registration id: " + menuId);
        }

        modBus.addListener(RegisterEvent.class, event -> {
            if (event.getRegistryKey().equals(Registries.MENU)) {
                event.register(Registries.MENU, menuId, entry::createAndBindMenuType);
            }
        });
        return entry.handle;
    }

    /**
     * Looks up a registered dynamic menu handle by {@code menuId}, or {@code null} if unknown.
     */
    public static ETMenuHandle<?> handle(Identifier menuId) {
        if (menuId == null) {
            return null;
        }
        RegistrationEntry<?> entry = ENTRIES.get(menuId);
        return entry != null ? entry.handle : null;
    }

    public static boolean isRegistered(Identifier menuId) {
        return menuId != null && ENTRIES.containsKey(menuId);
    }

    public static Collection<ETMenuHandle<?>> handles() {
        return ENTRIES.values().stream()
                .<ETMenuHandle<?>>map(e -> e.handle)
                .toList();
    }

    /**
     * Internal hook used by {@code ETLibMod} to create and bind the built-in {@code etlib:dynamic_ui}
     * {@link MenuType}.
     */
    @SuppressWarnings("unchecked")
    public static MenuType<ETDynamicMenu> createAndBindDefaultMenuType() {
        RegistrationEntry<ETDynamicMenu> entry =
                (RegistrationEntry<ETDynamicMenu>) ENTRIES.get(DEFAULT_DYNAMIC_MENU_ID);
        return entry.createAndBindMenuType();
    }

    /**
     * Internal hook used by {@code ETLibClientMod} during {@code RegisterMenuScreensEvent} to bind
     * {@code ETDynamicScreen} to all bound dynamic menus requesting the default screen.
     */
    public static void forEachScreenBindableMenu(Consumer<ETMenuHandle<?>> action) {
        Objects.requireNonNull(action, "action");
        for (RegistrationEntry<?> entry : List.copyOf(ENTRIES.values())) {
            if (entry.bindDefaultScreen && entry.handle.isBound()) {
                action.accept(entry.handle);
            }
        }
    }

    /**
     * Decodes and instantiates the dynamic menu registered under {@code menuId} from the network buffer.
     */
    @SuppressWarnings("unchecked")
    public static <M extends ETDynamicMenu> M fromNetwork(
            Identifier menuId,
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf buf
    ) {
        Objects.requireNonNull(menuId, "menuId");
        RegistrationEntry<M> entry = (RegistrationEntry<M>) ENTRIES.get(menuId);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown dynamic menu id: " + menuId);
        }
        return entry.fromNetwork(containerId, playerInventory, buf);
    }

    /**
     * Package-private entry lookup for {@link ETUIManager} and unit tests.
     */
    @SuppressWarnings("unchecked")
    static <M extends ETDynamicMenu> RegistrationEntry<M> requireEntry(Identifier menuId) {
        Objects.requireNonNull(menuId, "menuId");
        RegistrationEntry<M> entry = (RegistrationEntry<M>) ENTRIES.get(menuId);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown dynamic menu id: " + menuId);
        }
        return entry;
    }

    /**
     * Removes a custom registered dynamic menu (primarily intended for unit tests).
     * Cannot remove {@link #DEFAULT_DYNAMIC_MENU_ID}.
     */
    public static void unregisterMenu(Identifier menuId) {
        if (menuId != null && !DEFAULT_DYNAMIC_MENU_ID.equals(menuId)) {
            ENTRIES.remove(menuId);
        }
    }
}
