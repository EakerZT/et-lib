package xyz.eaker.etlib.ui.neoforge;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import xyz.eaker.etlib.api.ui.ETMenu;
import xyz.eaker.etlib.api.ui.ETMenus;
import xyz.eaker.etlib.api.ui.ETSlot;
import xyz.eaker.etlib.api.ui.ETUI;
import xyz.eaker.etlib.api.ui.ETUIContext;
import xyz.eaker.etlib.api.ui.ETUIFactory;
import xyz.eaker.etlib.api.ui.IETUIBaseHolder;
import xyz.eaker.etlib.neoforge.ETLibMod;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.render.UITheme;

/**
 * Dynamic {@link ETMenu} hosting any {@link ETUIFactory} + {@link IETUIBaseHolder} UI on both
 * server and client.
 *
 * <p>Downstream mods may subclass {@code ETDynamicMenu} (forwarding {@link Init} to
 * {@link #ETDynamicMenu(Init)}) and register their concrete menu class via
 * {@link ETMenus#register} so third-party integrations keyed by concrete Java menu class
 * (such as recipe viewers) never collide across mods.
 */
public class ETDynamicMenu extends ETMenu {

    private static final Logger LOGGER = LoggerFactory.getLogger(ETDynamicMenu.class);

    /**
     * Built-in constructor reference for ETLib's default {@code etlib:dynamic_ui} menu.
     */
    public static final IConstructor<ETDynamicMenu> DEFAULT_CONSTRUCTOR = ETDynamicMenu::new;

    /**
     * Factory contract for constructing an {@link ETDynamicMenu} (or downstream subclass)
     * from an opaque framework {@link Init} descriptor.
     */
    @FunctionalInterface
    public interface IConstructor<M extends ETDynamicMenu> {
        M create(Init init);
    }

    /**
     * Opaque initialization carrier passed to {@link #ETDynamicMenu(Init)}.
     * Constructed exclusively by ETLib so UI building always runs in a second phase
     * after all subclass constructors and field initializers have completed.
     */
    public static final class Init {
        private final Identifier menuId;
        private final MenuType<?> menuType;
        private final int containerId;
        private final Inventory playerInventory;
        private final ETUIFactory<Object> factory;
        private final Object data;

        @SuppressWarnings("unchecked")
        private <D> Init(
                Identifier menuId,
                MenuType<?> menuType,
                int containerId,
                Inventory playerInventory,
                ETUIFactory<D> factory,
                D data
        ) {
            this.menuId = Objects.requireNonNull(menuId, "menuId");
            this.menuType = Objects.requireNonNull(menuType, "menuType");
            this.containerId = containerId;
            this.playerInventory = Objects.requireNonNull(playerInventory, "playerInventory");
            Objects.requireNonNull(playerInventory.player, "playerInventory.player");
            this.factory = (ETUIFactory<Object>) Objects.requireNonNull(factory, "factory");
            this.data = Objects.requireNonNull(data, "data");
        }

        public Identifier menuId() {
            return menuId;
        }

        public MenuType<?> menuType() {
            return menuType;
        }

        public int containerId() {
            return containerId;
        }

        public Inventory playerInventory() {
            return playerInventory;
        }

        public ETUIFactory<?> factory() {
            return factory;
        }

        public Object data() {
            return data;
        }
    }

    private final Identifier menuId;
    private final ETUIFactory<Object> factory;
    private final Object data;
    private final Level initialLevel;
    private IETUIBaseHolder<?> initialHolder;
    private UIElement builtUI;
    private UITheme theme;
    private boolean uiInitialized;

    /**
     * Protected constructor for downstream custom dynamic menu subclasses registered via
     * {@link ETMenus#register}. Does NOT invoke {@code holder.buildUI(ctx)} yet; the framework
     * runs UI construction once after the subclass constructor returns.
     */
    protected ETDynamicMenu(Init init) {
        super(Objects.requireNonNull(init, "init").menuType(), init.containerId(), init.playerInventory().player);
        this.menuId = init.menuId();
        this.factory = init.factory;
        this.data = init.data();
        this.initialLevel = player.level();
    }

    /**
     * Legacy direct constructor preserved for backward compatibility with ETLib 0.3 callers
     * targeting the built-in {@code etlib:dynamic_ui} menu.
     *
     * <p>Custom subclasses MUST use {@link #ETDynamicMenu(Init)} and register via {@link ETMenus#register}.
     */
    public <D> ETDynamicMenu(int containerId, Inventory playerInventory, ETUIFactory<D> factory, D data) {
        this(new Init(
                ETMenus.DEFAULT_DYNAMIC_MENU_ID,
                ETLibMod.DYNAMIC_MENU.get(),
                containerId,
                playerInventory,
                factory,
                data
        ));
        if (getClass() != ETDynamicMenu.class) {
            ETClientMenuSessionTracker.untrack(this);
            throw new IllegalStateException(
                    "Subclasses of ETDynamicMenu (" + getClass().getName()
                            + ") must declare ETDynamicMenu(ETDynamicMenu.Init) and be instantiated via ETMenus / ETUIManager");
        }
        try {
            if (!supportsFactory(factory)) {
                throw new IllegalArgumentException(
                        "Dynamic menu '" + menuId + "' does not support ETUIFactory '" + factory.id() + "'");
            }
            initializeUI(playerInventory);
        } catch (Throwable t) {
            ETClientMenuSessionTracker.untrack(this);
            throw t;
        }
    }

    /**
     * Framework entry point performing two-phase instantiation:
     * <ol>
     *   <li>Constructs the concrete menu subclass {@code M} completely;</li>
     *   <li>Validates {@link #getType()} and {@link #supportsFactory(ETUIFactory)};</li>
     *   <li>Invokes {@code holder.buildUI(ctx)} once with this menu's data store and hooks.</li>
     * </ol>
     */
    public static <M extends ETDynamicMenu, D> M instantiate(
            Identifier menuId,
            MenuType<M> menuType,
            IConstructor<M> constructor,
            int containerId,
            Inventory playerInventory,
            ETUIFactory<D> factory,
            D data
    ) {
        Objects.requireNonNull(constructor, "constructor");
        Init init = new Init(menuId, menuType, containerId, playerInventory, factory, data);
        M menu = constructor.create(init);
        if (menu == null) {
            throw new IllegalStateException("Menu constructor returned null for dynamic menu '" + menuId + "'");
        }
        try {
            if (menu.getType() != menuType) {
                throw new IllegalStateException(
                        "Dynamic menu '" + menuId + "' (" + menu.getClass().getName()
                                + ") reported mismatched MenuType: expected " + menuType + ", got " + menu.getType());
            }
            if (!menu.supportsFactory(factory)) {
                throw new IllegalArgumentException(
                        "Dynamic menu '" + menuId + "' (" + menu.getClass().getName()
                                + ") rejected ETUIFactory '" + factory.id() + "'");
            }
            ((ETDynamicMenu) menu).initializeUI(playerInventory);
            return menu;
        } catch (Throwable t) {
            ETClientMenuSessionTracker.untrack(menu);
            throw t;
        }
    }

    /**
     * Optional hook allowing a custom menu subclass to restrict which {@link ETUIFactory} instances
     * may open it. Returning {@code false} causes both server open and client network decoding to fail fast.
     */
    protected boolean supportsFactory(ETUIFactory<?> factory) {
        return true;
    }

    private void initializeUI(Inventory playerInventory) {
        if (this.uiInitialized) {
            throw new IllegalStateException("ETDynamicMenu UI already initialized for '" + menuId + "'");
        }
        boolean isClient = initialLevel != null && initialLevel.isClientSide();
        IETUIBaseHolder<Object> holder = factory.resolveHolder(data);
        this.initialHolder = holder;
        if (holder == null) {
            LOGGER.warn("ETUIFactory {} could not resolve holder on {} for menu {} and data {}",
                    factory.id(), isClient ? "client" : "server", menuId, data);
            this.builtUI = isClient ? ETUI.column() : null;
            this.theme = null;
            this.uiInitialized = true;
            return;
        }

        ETUIContext<Object> ctx = new ETUIContext<>(
                data,
                player,
                playerInventory,
                isClient,
                this.syncManager,
                new ETUIContext.ISlotRegistrar() {
                    @Override
                    public <S extends Slot> S addGroupedSlot(S slot, String groupName) {
                        return ETDynamicMenu.this.addGroupedSlot(slot, groupName);
                    }

                    @Override
                    public ETSlot addNamedSlot(String key, ETSlot slot, String groupName) {
                        return ETDynamicMenu.this.addNamedSlot(key, slot, groupName);
                    }

                    @Override
                    public ETSlot getOrCreateSlot(String key, Supplier<ETSlot> factory, String groupName) {
                        return ETDynamicMenu.this.getOrCreateSlot(key, factory, groupName);
                    }

                    @Override
                    public void addPlayerInventorySlots(Inventory inv) {
                        ETDynamicMenu.this.addPlayerInventorySlots(inv);
                    }
                },
                new ETUIContext.IMenuHooks() {
                    @Override
                    public Runnable addSlotClickHandler(ETMenu.ISlotClickHandler handler) {
                        return ETDynamicMenu.this.addSlotClickHandler(handler);
                    }

                    @Override
                    public Runnable addPickAllPredicate(BiPredicate<ItemStack, Slot> predicate) {
                        return ETDynamicMenu.this.addPickAllPredicate(predicate);
                    }

                    @Override
                    public Runnable addQuickMoveHandler(ETMenu.IQuickMoveHandler handler) {
                        return ETDynamicMenu.this.addQuickMoveHandler(handler);
                    }

                    @Override
                    public Runnable addBroadcastListener(Runnable listener) {
                        return ETDynamicMenu.this.addBroadcastListener(listener);
                    }

                    @Override
                    public Runnable addCloseListener(Consumer<Player> listener) {
                        return ETDynamicMenu.this.addCloseListener(listener);
                    }

                    @Override
                    public Runnable addSessionEndListener(Consumer<Player> listener) {
                        return ETDynamicMenu.this.addSessionEndListener(listener);
                    }
                },
                this.menuDataAccess()
        );

        UIElement root = holder.buildUI(ctx);
        this.builtUI = isClient ? (root != null ? root : ETUI.column()) : null;
        this.theme = ctx.theme() != null ? ctx.theme() : factory.theme(data);
        this.uiInitialized = true;
    }

    /**
     * Client-side network factory for the default {@code etlib:dynamic_ui} menu.
     */
    public static ETDynamicMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        return ETMenus.fromNetwork(ETMenus.DEFAULT_DYNAMIC_MENU_ID, containerId, playerInventory, buf);
    }

    public Identifier menuId() {
        return menuId;
    }

    public boolean isUIInitialized() {
        return uiInitialized;
    }

    public UIElement builtUI() {
        ensureInitialized();
        return builtUI;
    }

    public UITheme theme() {
        ensureInitialized();
        return theme;
    }

    public ETUIFactory<?> factory() {
        return factory;
    }

    public Object data() {
        return data;
    }

    private void ensureInitialized() {
        if (!uiInitialized) {
            throw new IllegalStateException("ETDynamicMenu '" + menuId + "' was not initialized via ETMenus / ETUIManager");
        }
    }

    @Override
    public boolean stillValid(Player player) {
        ensureInitialized();
        if (initialHolder == null) {
            return false;
        }
        if (factory.requireSameHolderInstance()) {
            if (player.level() != initialLevel) {
                return false;
            }
            if (factory.resolveHolder(data) != initialHolder) {
                return false;
            }
        }
        return factory.canInteractWith(player, data);
    }
}
