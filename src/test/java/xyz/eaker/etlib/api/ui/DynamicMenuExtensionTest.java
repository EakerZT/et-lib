package xyz.eaker.etlib.api.ui;

import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.core.UIRoot;
import xyz.eaker.etlib.ui.neoforge.ETClientMenuSessionTracker;
import xyz.eaker.etlib.ui.neoforge.ETDynamicMenu;
import xyz.eaker.etlib.ui.neoforge.SyncActionC2SPayload;
import xyz.eaker.etlib.ui.neoforge.SyncValueS2CPayload;
import xyz.eaker.etlib.ui.sync.ISyncCodec;
import xyz.eaker.etlib.ui.sync.ISyncTransport;
import xyz.eaker.etlib.ui.sync.SyncAction;
import xyz.eaker.etlib.ui.sync.SyncManager;
import xyz.eaker.etlib.ui.sync.SyncValue;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end verification of ETLib's dynamic menu extension requirements:
 * <ul>
 *   <li>Custom dynamic menu registration ({@link ETMenus}, {@link ETMenuHandle}) and concrete Java class isolation;</li>
 *   <li>Two-phase {@link ETDynamicMenu} construction preserving subclass field initialization order;</li>
 *   <li>Opening by default menu, custom {@link Identifier}, or {@link ETMenuHandle} via {@link ETUIManager};</li>
 *   <li>Per-instance local data sharing via {@link ETMenuKey} between {@link ETUIContext} and {@link ETMenu};</li>
 *   <li>Distinguishing screen removal (viewer round-trip) from menu session end ({@code onSessionEnd});</li>
 *   <li>Deterministic cleanup on container close/switch/invalidation/disconnect and late-packet rejection;</li>
 *   <li>Actionable diagnostics for duplicate IDs, type mismatches, unknown IDs, and factory mismatches.</li>
 * </ul>
 */
class DynamicMenuExtensionTest {

    private static Unsafe UNSAFE;

    @BeforeAll
    static void bootMinecraftRegistries() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        UNSAFE = (Unsafe) f.get(null);

        if (FMLLoader.getCurrentOrNull() == null) {
            FMLLoader stubLoader = (FMLLoader) UNSAFE.allocateInstance(FMLLoader.class);
            Field modListField = FMLLoader.class.getDeclaredField("loadingModList");
            modListField.setAccessible(true);
            modListField.set(stubLoader, LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()));

            Field distField = FMLLoader.class.getDeclaredField("dist");
            distField.setAccessible(true);
            distField.set(stubLoader, Dist.CLIENT);

            Field currentField = FMLLoader.class.getDeclaredField("current");
            currentField.setAccessible(true);
            @SuppressWarnings("unchecked")
            AtomicReference<FMLLoader> currentRef = (AtomicReference<FMLLoader>) currentField.get(null);
            currentRef.compareAndSet(null, stubLoader);
        }

        Field booted = Bootstrap.class.getDeclaredField("isBootstrapped");
        booted.setAccessible(true);
        booted.setBoolean(null, true);

        if (!ETMenus.DEFAULT_DYNAMIC_MENU.isBound()) {
            ETMenus.createAndBindDefaultMenuType();
        }
    }

    private final List<Identifier> registeredMenuIds = new ArrayList<>();
    private final List<Identifier> registeredFactoryIds = new ArrayList<>();

    @AfterEach
    void cleanupRegistrationsAndTracker() {
        ETClientMenuSessionTracker.endAllSessions();
        for (Identifier menuId : registeredMenuIds) {
            ETMenus.unregisterMenu(menuId);
        }
        registeredMenuIds.clear();
        for (Identifier factoryId : registeredFactoryIds) {
            ETUIManager.unregisterFactory(factoryId);
        }
        registeredFactoryIds.clear();
    }

    // --- Lightweight headless test stubs for Level & Player ---

    static class StubPlayer extends Player {
        Level stubLevel;
        boolean closeContainerCalled;

        private StubPlayer() {
            super(null, null);
        }

        @Override
        public Level level() {
            return stubLevel;
        }

        @Override
        public GameType gameMode() {
            return GameType.SURVIVAL;
        }

        @Override
        public void closeContainer() {
            this.closeContainerCalled = true;
            if (this.containerMenu != null) {
                this.containerMenu.removed(this);
            }
            this.containerMenu = this.inventoryMenu;
        }
    }

    private static IPayloadContext stubPayloadContext(Player player) {
        return (IPayloadContext) Proxy.newProxyInstance(
                IPayloadContext.class.getClassLoader(),
                new Class<?>[]{IPayloadContext.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "player" -> player;
                    case "enqueueWork" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Runnable r) {
                            r.run();
                        }
                        yield CompletableFuture.completedFuture(null);
                    }
                    default -> null;
                }
        );
    }

    private record PlayerEnv(StubPlayer player, Inventory inventory, Level level) {}

    private static PlayerEnv createPlayerEnv(boolean isClient) {
        try {
            Level level = (Level) UNSAFE.allocateInstance(ServerLevel.class);
            Field clientFlag = Level.class.getDeclaredField("isClientSide");
            clientFlag.setAccessible(true);
            clientFlag.setBoolean(level, isClient);
            Field regField = Level.class.getDeclaredField("registryAccess");
            regField.setAccessible(true);
            regField.set(level, RegistryAccess.EMPTY);

            StubPlayer player = (StubPlayer) UNSAFE.allocateInstance(StubPlayer.class);
            player.stubLevel = level;
            Inventory inv = new Inventory(player, new EntityEquipment());
            return new PlayerEnv(player, inv, level);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private <M extends ETDynamicMenu> ETMenuHandle<M> registerAndBindTestMenu(
            Identifier id,
            ETDynamicMenu.IConstructor<M> constructor
    ) {
        IEventBus bus = BusBuilder.builder().build();
        ETMenuHandle<M> handle = ETMenus.register(bus, id, constructor);
        registeredMenuIds.add(id);
        ETMenus.<M>requireEntry(id).createAndBindMenuType();
        return handle;
    }

    private <D, F extends ETUIFactory<D>> F registerTestFactory(F factory) {
        ETUIManager.registerFactory(factory);
        registeredFactoryIds.add(factory.id());
        return factory;
    }

    private static RegistryFriendlyByteBuf newBuf() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
    }

    // --- Domain fixtures mirroring Endless Tech & JIV integration ---

    interface IRecipeTransfer {
        String machineKind();

        boolean supportsRecipeType(String recipeType);

        String simulateTransfer(String recipeId);
    }

    static final class MachineTransferSession implements IRecipeTransfer {
        private final String machineKind;
        private final String supportedRecipeType;
        private final Player owner;
        private final boolean clientSide;
        final AtomicBoolean disposed = new AtomicBoolean(false);
        final SyncAction<Integer> requestTransferAction;
        final SyncValue<String> transferResultValue;
        final List<String> receivedResults = new ArrayList<>();

        MachineTransferSession(
                ETUIContext<?> ctx,
                String machineKind,
                String supportedRecipeType,
                AtomicReference<String> serverLastResult
        ) {
            this.machineKind = machineKind;
            this.supportedRecipeType = supportedRecipeType;
            this.owner = ctx.player();
            this.clientSide = ctx.isClient();

            this.requestTransferAction = ctx.syncAction("transfer_req",
                    new SyncAction<>(ISyncCodec.INT, reqId -> {
                        if (!ctx.isClient()) {
                            serverLastResult.set("OK:" + machineKind + ":req#" + reqId);
                        }
                    }));
            this.transferResultValue = ctx.syncValue("transfer_res",
                    SyncValue.readOnly(ISyncCodec.STRING, "", serverLastResult::get));
            if (ctx.isClient()) {
                this.transferResultValue.state().subscribe(val -> {
                    if (!val.isEmpty()) {
                        receivedResults.add(val);
                    }
                });
            }
            ctx.onSessionEnd(p -> disposed.set(true));
        }

        @Override
        public String machineKind() {
            return machineKind;
        }

        @Override
        public boolean supportsRecipeType(String recipeType) {
            return supportedRecipeType.equals(recipeType);
        }

        @Override
        public String simulateTransfer(String recipeId) {
            if (disposed.get()) {
                return "ERR_SESSION_ENDED";
            }
            return recipeId.startsWith("missing_") ? "MISSING_SLOTS:[0]" : "READY:" + machineKind;
        }

        Player owner() {
            return owner;
        }

        boolean isClientSide() {
            return clientSide;
        }
    }

    static final ETMenuKey<IRecipeTransfer> TRANSFER_KEY =
            ETMenuKey.create(Identifier.fromNamespaceAndPath("endlesstech", "recipe_transfer"), IRecipeTransfer.class);

    static final ETMenuKey<String> UNMOUNTED_CAPABILITY_KEY =
            ETMenuKey.create(Identifier.fromNamespaceAndPath("endlesstech", "diagnostics"), String.class);

    static final ETMenuKey<String> SUBCLASS_INIT_PROBE_KEY =
            ETMenuKey.create(Identifier.fromNamespaceAndPath("endlesstech", "init_probe"), String.class);

    public static final class ModAMachineMenu extends ETDynamicMenu {
        // Subclass field initializer: must run BEFORE buildUI(ctx) executes!
        private final String modSignature = "mod_a_initialized";
        private String capturedDuringBuild = "not_run";

        public ModAMachineMenu(Init init) {
            super(init);
        }

        public String modSignature() {
            return modSignature;
        }

        public String capturedDuringBuild() {
            return capturedDuringBuild;
        }

        void recordBuildObservation(String value) {
            this.capturedDuringBuild = value;
        }
    }

    public static final class ModBMachineMenu extends ETDynamicMenu {
        public ModBMachineMenu(Init init) {
            super(init);
        }
    }

    public static final class RestrictedFactoryMenu extends ETDynamicMenu {
        private static final Identifier ALLOWED_FACTORY_ID =
                Identifier.fromNamespaceAndPath("testmod", "allowed_factory");

        public RestrictedFactoryMenu(Init init) {
            super(init);
        }

        @Override
        protected boolean supportsFactory(ETUIFactory<?> factory) {
            return ALLOWED_FACTORY_ID.equals(factory.id());
        }
    }

    record MachineLocator(String deviceId, boolean clientSide) {}

    static final class TestMachineHolder implements IETUIBaseHolder<MachineLocator> {
        final String deviceId;
        final String recipeType;
        final SimpleContainer machineInventory = new SimpleContainer(2);
        final AtomicInteger serverBuilds = new AtomicInteger();
        final AtomicInteger clientBuilds = new AtomicInteger();
        final AtomicReference<String> serverResult = new AtomicReference<>("");
        volatile boolean valid = true;

        TestMachineHolder(String deviceId, String recipeType) {
            this.deviceId = deviceId;
            this.recipeType = recipeType;
        }

        @Override
        public UIElement buildUI(ETUIContext<MachineLocator> ctx) {
            if (ctx.isClient()) {
                clientBuilds.incrementAndGet();
            } else {
                serverBuilds.incrementAndGet();
            }
            ctx.addNamedSlot("in_0", new ETSlot(machineInventory, 0), "input");
            ctx.addNamedSlot("out_0", new ETSlot(machineInventory, 1), "output");
            ctx.addPlayerInventorySlots();

            if (!"plain_chest".equals(deviceId)) {
                MachineTransferSession session = new MachineTransferSession(ctx, deviceId, recipeType, serverResult);
                ctx.set(TRANSFER_KEY, session);
            }
            return ETUI.column(
                    ETUI.slot("in_0", "input"),
                    ETUI.slot("out_0", "output"),
                    ETUI.playerInventory()
            );
        }

        @Override
        public boolean stillValid(Player player, MachineLocator data) {
            return valid;
        }
    }

    static final class TestMachineUIFactory extends ETUIFactory<MachineLocator> {
        private final Map<String, TestMachineHolder> serverHolders = new ConcurrentHashMap<>();
        private final Map<String, TestMachineHolder> clientHolders = new ConcurrentHashMap<>();

        TestMachineUIFactory(Identifier id) {
            super(id);
        }

        void putHolder(TestMachineHolder serverHolder, TestMachineHolder clientHolder) {
            serverHolders.put(serverHolder.deviceId, serverHolder);
            clientHolders.put(clientHolder.deviceId, clientHolder);
        }

        @Override
        public void writeData(MachineLocator data, RegistryFriendlyByteBuf buf) {
            buf.writeUtf(data.deviceId());
        }

        @Override
        public MachineLocator readData(Player player, RegistryFriendlyByteBuf buf) {
            return new MachineLocator(buf.readUtf(), true);
        }

        @Override
        public IETUIBaseHolder<MachineLocator> resolveHolder(MachineLocator data) {
            return (data.clientSide() ? clientHolders : serverHolders).get(data.deviceId());
        }
    }

    // =========================================================================
    // Acceptance 1 & 4: Default menu compatibility + Server/Client parity
    // =========================================================================

    @Test
    void defaultDynamicMenuEntryRemainsCompatibleAndMatchesAcrossSides() {
        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("testmod", "default_compat_factory")));
        TestMachineHolder serverHolder = new TestMachineHolder("furnace_0", "SMELTING");
        TestMachineHolder clientHolder = new TestMachineHolder("furnace_0", "SMELTING");
        factory.putHolder(serverHolder, clientHolder);

        PlayerEnv serverEnv = createPlayerEnv(false);
        PlayerEnv clientEnv = createPlayerEnv(true);

        // Legacy default menu path (etlib:dynamic_ui)
        ETDynamicMenu serverMenu = ETUIManager.createValidatedServerMenu(
                ETMenus.DEFAULT_DYNAMIC_MENU_ID, 7, serverEnv.inventory(), factory, new MachineLocator("furnace_0", false));

        RegistryFriendlyByteBuf buf = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("furnace_0", false), buf);
        ETDynamicMenu clientMenu = ETDynamicMenu.fromNetwork(7, clientEnv.inventory(), buf);

        assertEquals(ETDynamicMenu.class, serverMenu.getClass());
        assertEquals(ETDynamicMenu.class, clientMenu.getClass());
        assertSame(ETMenus.DEFAULT_DYNAMIC_MENU.get(), serverMenu.getType());
        assertSame(serverMenu.getType(), clientMenu.getType());

        // Build ran exactly once per side; slots match 1:1 in order (2 machine + 36 player = 38)
        assertEquals(1, serverHolder.serverBuilds.get());
        assertEquals(0, serverHolder.clientBuilds.get());
        assertEquals(1, clientHolder.clientBuilds.get());
        assertEquals(0, clientHolder.serverBuilds.get());
        assertEquals(38, serverMenu.slots.size());
        assertEquals(serverMenu.slots.size(), clientMenu.slots.size());
        for (int i = 0; i < serverMenu.slots.size(); i++) {
            Slot sSlot = serverMenu.slots.get(i);
            Slot cSlot = clientMenu.slots.get(i);
            assertEquals(sSlot.getContainerSlot(), cSlot.getContainerSlot(), "Slot container index mismatch at " + i);
        }

        // Local instance objects exist independently on each side and were NOT sent across the network
        IRecipeTransfer sTransfer = serverMenu.get(TRANSFER_KEY).orElseThrow();
        IRecipeTransfer cTransfer = clientMenu.get(TRANSFER_KEY).orElseThrow();
        assertNotSame(sTransfer, cTransfer);
        assertFalse(((MachineTransferSession) sTransfer).isClientSide());
        assertTrue(((MachineTransferSession) cTransfer).isClientSide());
    }

    // =========================================================================
    // Acceptance 2: Concrete menu subclass isolation (JIV Table.put simulation)
    //               + Two-phase construction (subclass fields ready before buildUI)
    // =========================================================================

    @Test
    void separateModMenuSubclassesIsolateClassKeyedViewerHandlersRegardlessOfLoadOrder() {
        record HandlerKey(Class<? extends AbstractContainerMenu> menuClass, String recipeType) {}

        // Baseline problem demonstration: sharing ETDynamicMenu.class overwrites the earlier mod's handler
        Map<HandlerKey, String> sharedRegistry = new HashMap<>();
        sharedRegistry.put(new HandlerKey(ETDynamicMenu.class, "SMELTING"), "ModA_Handler");
        sharedRegistry.put(new HandlerKey(ETDynamicMenu.class, "SMELTING"), "ModB_Handler");
        assertEquals("ModB_Handler", sharedRegistry.get(new HandlerKey(ETDynamicMenu.class, "SMELTING")));

        // Solution: Mod A and Mod B each register their own concrete ETDynamicMenu subclass
        ETMenuHandle<ModAMachineMenu> modAMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("moda", "machine"), ModAMachineMenu::new);
        ETMenuHandle<ModBMachineMenu> modBMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("modb", "machine"), ModBMachineMenu::new);

        // Order 1: Mod A then Mod B
        Map<HandlerKey, String> orderAB = new HashMap<>();
        orderAB.put(new HandlerKey(ModAMachineMenu.class, "SMELTING"), "ModA_Handler");
        orderAB.put(new HandlerKey(ModBMachineMenu.class, "SMELTING"), "ModB_Handler");

        // Order 2: Mod B then Mod A
        Map<HandlerKey, String> orderBA = new HashMap<>();
        orderBA.put(new HandlerKey(ModBMachineMenu.class, "SMELTING"), "ModB_Handler");
        orderBA.put(new HandlerKey(ModAMachineMenu.class, "SMELTING"), "ModA_Handler");

        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("testmod", "multi_mod_factory")));
        TestMachineHolder holder = new TestMachineHolder("smelter", "SMELTING");
        factory.putHolder(holder, new TestMachineHolder("smelter", "SMELTING"));

        PlayerEnv env = createPlayerEnv(false);
        ModAMachineMenu instanceA = ETUIManager.createValidatedServerMenu(
                modAMenu.id(), 10, env.inventory(), factory, new MachineLocator("smelter", false));
        ModBMachineMenu instanceB = ETUIManager.createValidatedServerMenu(
                modBMenu.id(), 11, env.inventory(), factory, new MachineLocator("smelter", false));

        assertNotEquals(instanceA.getClass(), instanceB.getClass());
        assertNotSame(instanceA.getType(), instanceB.getType());
        assertSame(modAMenu.get(), instanceA.getType());
        assertSame(modBMenu.get(), instanceB.getType());

        assertEquals("ModA_Handler", orderAB.get(new HandlerKey(instanceA.getClass(), "SMELTING")));
        assertEquals("ModB_Handler", orderAB.get(new HandlerKey(instanceB.getClass(), "SMELTING")));
        assertEquals("ModA_Handler", orderBA.get(new HandlerKey(instanceA.getClass(), "SMELTING")));
        assertEquals("ModB_Handler", orderBA.get(new HandlerKey(instanceB.getClass(), "SMELTING")));
    }

    @Test
    void twoPhaseInitializationRunsBuildUIAfterSubclassFieldsAreInitialized() {
        AtomicReference<ModAMachineMenu> currentConstructedMenu = new AtomicReference<>();
        ETMenuHandle<ModAMachineMenu> modAMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("moda", "two_phase"),
                init -> {
                    ModAMachineMenu created = new ModAMachineMenu(init);
                    currentConstructedMenu.set(created);
                    return created;
                });

        Identifier factoryId = Identifier.fromNamespaceAndPath("moda", "two_phase_factory");
        ETUIFactory<String> probeFactory = registerTestFactory(new ETUIFactory<>(factoryId) {
            @Override
            public void writeData(String data, RegistryFriendlyByteBuf buf) {
                buf.writeUtf(data);
            }

            @Override
            public String readData(Player player, RegistryFriendlyByteBuf buf) {
                return buf.readUtf();
            }

            @Override
            public IETUIBaseHolder<String> resolveHolder(String data) {
                return ctx -> {
                    // At buildUI time, subclass constructor and field initializers MUST already have finished!
                    ModAMachineMenu menu = currentConstructedMenu.get();
                    assertNotNull(menu, "Subclass constructor must finish before buildUI runs");
                    assertEquals("mod_a_initialized", menu.modSignature());
                    menu.recordBuildObservation("seen:" + menu.modSignature());
                    ctx.set(SUBCLASS_INIT_PROBE_KEY, menu.modSignature());
                    return ETUI.column();
                };
            }
        });

        PlayerEnv serverEnv = createPlayerEnv(false);
        ModAMachineMenu menu = ETUIManager.createValidatedServerMenu(
                modAMenu.id(), 15, serverEnv.inventory(), probeFactory, "probe");

        assertEquals("seen:mod_a_initialized", menu.capturedDuringBuild());
        assertEquals(Optional.of("mod_a_initialized"), menu.get(SUBCLASS_INIT_PROBE_KEY));
    }

    // =========================================================================
    // Acceptance 3: Same menu subclass across different devices & multiple players
    // =========================================================================

    @Test
    void singleCustomMenuSubclassIsolatesCapabilitiesPerDeviceAndPerPlayer() {
        ETMenuHandle<ModAMachineMenu> machineMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("endlesstech", "machine"), ModAMachineMenu::new);
        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("endlesstech", "machine_factory")));

        TestMachineHolder crusherServer = new TestMachineHolder("crusher", "CRUSHING");
        TestMachineHolder assemblerServer = new TestMachineHolder("assembler", "ASSEMBLING");
        TestMachineHolder plainChestServer = new TestMachineHolder("plain_chest", "NONE");
        factory.putHolder(crusherServer, new TestMachineHolder("crusher", "CRUSHING"));
        factory.putHolder(assemblerServer, new TestMachineHolder("assembler", "ASSEMBLING"));
        factory.putHolder(plainChestServer, new TestMachineHolder("plain_chest", "NONE"));

        PlayerEnv player1 = createPlayerEnv(false);
        PlayerEnv player2 = createPlayerEnv(false);

        // 1. Same menu class opens crusher vs assembler -> distinct device transfer handlers
        ModAMachineMenu crusherMenu = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 21, player1.inventory(), factory, new MachineLocator("crusher", false));
        ModAMachineMenu assemblerMenu = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 22, player1.inventory(), factory, new MachineLocator("assembler", false));
        ModAMachineMenu plainMenu = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 23, player1.inventory(), factory, new MachineLocator("plain_chest", false));

        assertSame(crusherMenu.getClass(), assemblerMenu.getClass());
        assertEquals("crusher", crusherMenu.get(TRANSFER_KEY).orElseThrow().machineKind());
        assertTrue(crusherMenu.get(TRANSFER_KEY).orElseThrow().supportsRecipeType("CRUSHING"));
        assertFalse(crusherMenu.get(TRANSFER_KEY).orElseThrow().supportsRecipeType("ASSEMBLING"));

        assertEquals("assembler", assemblerMenu.get(TRANSFER_KEY).orElseThrow().machineKind());
        assertTrue(assemblerMenu.get(TRANSFER_KEY).orElseThrow().supportsRecipeType("ASSEMBLING"));

        // Unmounted capabilities safely return Optional.empty()
        assertEquals(Optional.empty(), crusherMenu.get(UNMOUNTED_CAPABILITY_KEY));
        assertFalse(crusherMenu.has(UNMOUNTED_CAPABILITY_KEY));
        assertEquals(Optional.empty(), plainMenu.get(TRANSFER_KEY));

        // 2. Two players opening the exact same assembler device simultaneously do not share sessions
        ModAMachineMenu p1Assembler = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 31, player1.inventory(), factory, new MachineLocator("assembler", false));
        ModAMachineMenu p2Assembler = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 32, player2.inventory(), factory, new MachineLocator("assembler", false));

        MachineTransferSession s1 = (MachineTransferSession) p1Assembler.get(TRANSFER_KEY).orElseThrow();
        MachineTransferSession s2 = (MachineTransferSession) p2Assembler.get(TRANSFER_KEY).orElseThrow();
        assertNotSame(s1, s2);
        assertSame(player1.player(), s1.owner());
        assertSame(player2.player(), s2.owner());

        // Player 1 closing their menu does not dispose Player 2's transfer session
        p1Assembler.removed(player1.player());
        assertTrue(s1.disposed.get());
        assertFalse(s2.disposed.get());
    }

    // =========================================================================
    // Acceptance 5 & 6: Viewer screen switch vs genuine session end, resize,
    //                   disconnect, invalidation, and late-packet isolation
    // =========================================================================

    @Test
    void viewerScreenRemovalPreservesClientSessionUntilGenuineContainerCloseOrDisconnect() {
        ETMenuHandle<ModAMachineMenu> machineMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("endlesstech", "viewer_machine"), ModAMachineMenu::new);
        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("endlesstech", "viewer_factory")));
        TestMachineHolder serverHolder = new TestMachineHolder("assembler_v", "ASSEMBLING");
        TestMachineHolder clientHolder = new TestMachineHolder("assembler_v", "ASSEMBLING");
        factory.putHolder(serverHolder, clientHolder);

        PlayerEnv serverEnv = createPlayerEnv(false);
        PlayerEnv clientEnv = createPlayerEnv(true);

        ModAMachineMenu serverMenu = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 40, serverEnv.inventory(), factory, new MachineLocator("assembler_v", false));
        serverEnv.player().containerMenu = serverMenu;

        RegistryFriendlyByteBuf openBuf = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("assembler_v", false), openBuf);
        ModAMachineMenu clientMenu = ETMenus.fromNetwork(machineMenu.id(), 40, clientEnv.inventory(), openBuf);
        // Simulate Minecraft ClientPayloadHandler assigning player.containerMenu = clientMenu
        clientEnv.player().containerMenu = clientMenu;

        AtomicInteger legacyCloseCount = new AtomicInteger();
        AtomicInteger sessionEndCount = new AtomicInteger();
        clientMenu.addCloseListener(() -> legacyCloseCount.incrementAndGet());
        clientMenu.addSessionEndListener(() -> sessionEndCount.incrementAndGet());

        MachineTransferSession clientTransfer =
                (MachineTransferSession) clientMenu.get(TRANSFER_KEY).orElseThrow();

        // 1. Player clicks arrow / presses 'R' to open JIV RecipesGui:
        //    AbstractContainerScreen.removed() calls clientMenu.removed(clientPlayer),
        //    while clientPlayer.containerMenu IS STILL clientMenu!
        clientMenu.removed(clientEnv.player());
        ETClientMenuSessionTracker.sweepActiveSessions(clientEnv.player());

        assertEquals(1, legacyCloseCount.get(), "Legacy onClose keeps 0.3 compatibility on first removed()");
        assertEquals(0, sessionEndCount.get(), "onSessionEnd MUST NOT fire while player.containerMenu == menu");
        assertFalse(clientMenu.isSessionEnded());
        assertFalse(clientTransfer.disposed.get());

        // JIV queries transfer handler while in RecipesGui (including missing-item simulation)
        assertSame(clientTransfer, clientMenu.get(TRANSFER_KEY).orElseThrow());
        assertEquals("MISSING_SLOTS:[0]", clientTransfer.simulateTransfer("missing_gears"));
        assertEquals("READY:assembler_v", clientTransfer.simulateTransfer("iron_gear"));

        // 2. Player returns from JIV to machine screen & resizes window:
        //    UIRoot re-mounts menu.builtUI() and resizes without calling holder.buildUI(ctx) again
        UIRoot remountedRoot = new UIRoot(clientMenu.builtUI());
        remountedRoot.resize(480, 320);
        remountedRoot.layoutIfNeeded();
        remountedRoot.resize(640, 360);
        remountedRoot.layoutIfNeeded();
        assertEquals(1, clientHolder.clientBuilds.get(), "Resize/remount must never re-run holder.buildUI(ctx)");
        assertSame(clientTransfer, clientMenu.get(TRANSFER_KEY).orElseThrow());

        // 3. Player genuinely closes container (LocalPlayer.clientSideCloseContainer sets containerMenu = null/inventoryMenu first)
        clientEnv.player().containerMenu = null;
        clientMenu.removed(clientEnv.player());
        // Repeated removed() or tracker sweep must NOT fire sessionEnd a second time
        clientMenu.removed(clientEnv.player());
        ETClientMenuSessionTracker.sweepActiveSessions(clientEnv.player());

        assertTrue(clientMenu.isSessionEnded());
        assertTrue(clientTransfer.disposed.get());
        assertEquals(1, sessionEndCount.get(), "onSessionEnd must fire at most once");
        assertEquals(0, ETClientMenuSessionTracker.trackedCount());
    }

    @Test
    void containerClosedWhileInsideViewerOrClientDisconnectCleansUpAndBlocksLateSync() {
        ETMenuHandle<ModAMachineMenu> machineMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("endlesstech", "disconnect_machine"), ModAMachineMenu::new);
        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("endlesstech", "disconnect_factory")));
        TestMachineHolder clientHolder = new TestMachineHolder("mixer", "MIXING");
        factory.putHolder(new TestMachineHolder("mixer", "MIXING"), clientHolder);

        // Case A: Container closed by server packet while player is sitting inside JIV (no second menu.removed call!)
        PlayerEnv clientEnv1 = createPlayerEnv(true);
        RegistryFriendlyByteBuf buf1 = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("mixer", false), buf1);
        ModAMachineMenu menu1 = ETMenus.fromNetwork(machineMenu.id(), 51, clientEnv1.inventory(), buf1);
        clientEnv1.player().containerMenu = menu1;

        AtomicInteger menu1Ended = new AtomicInteger();
        menu1.addSessionEndListener(menu1Ended::incrementAndGet);
        // Enter JIV -> screen removed while containerMenu == menu1
        menu1.removed(clientEnv1.player());
        assertEquals(0, menu1Ended.get());
        // Server closes container while JIV is open -> containerMenu becomes null without AbstractContainerScreen.removed()
        clientEnv1.player().containerMenu = null;
        ETClientMenuSessionTracker.sweepActiveSessions(clientEnv1.player());
        assertEquals(1, menu1Ended.get());
        assertTrue(menu1.isSessionEnded());

        // Case B: Client leaves world / disconnects while session is still active
        PlayerEnv clientEnv2 = createPlayerEnv(true);
        RegistryFriendlyByteBuf buf2 = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("mixer", false), buf2);
        ModAMachineMenu menu2 = ETMenus.fromNetwork(machineMenu.id(), 52, clientEnv2.inventory(), buf2);
        clientEnv2.player().containerMenu = menu2;

        AtomicInteger menu2Ended = new AtomicInteger();
        menu2.addSessionEndListener(menu2Ended::incrementAndGet);
        ETClientMenuSessionTracker.endAllSessions();
        assertEquals(1, menu2Ended.get());
        assertTrue(menu2.isSessionEnded());
        assertEquals(0, ETClientMenuSessionTracker.trackedCount());

        // Case C: New client ETMenu opening for the same player immediately ends the previous tracked session
        PlayerEnv clientEnv3 = createPlayerEnv(true);
        RegistryFriendlyByteBuf buf3a = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("mixer", false), buf3a);
        ModAMachineMenu oldMenu = ETMenus.fromNetwork(machineMenu.id(), 60, clientEnv3.inventory(), buf3a);
        clientEnv3.player().containerMenu = oldMenu;
        AtomicInteger oldEnded = new AtomicInteger();
        oldMenu.addSessionEndListener(oldEnded::incrementAndGet);

        RegistryFriendlyByteBuf buf3b = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("mixer", false), buf3b);
        ModAMachineMenu newMenu = ETMenus.fromNetwork(machineMenu.id(), 61, clientEnv3.inventory(), buf3b);
        clientEnv3.player().containerMenu = newMenu;

        assertEquals(1, oldEnded.get(), "Opening a replacement menu must immediately terminate the old session");
        assertFalse(newMenu.isSessionEnded());
    }

    @Test
    void invalidatedBlockRejectsStaleC2SRequestsAndLateS2CPacketsCannotAffectEndedOrNewMenus() {
        ETMenuHandle<ModAMachineMenu> machineMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("endlesstech", "packet_guard_machine"), ModAMachineMenu::new);
        TestMachineUIFactory factory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("endlesstech", "packet_guard_factory")));
        TestMachineHolder serverHolder = new TestMachineHolder("crusher_guard", "CRUSHING");
        TestMachineHolder clientHolder = new TestMachineHolder("crusher_guard", "CRUSHING");
        factory.putHolder(serverHolder, clientHolder);

        PlayerEnv serverEnv = createPlayerEnv(false);
        ModAMachineMenu serverMenu = ETUIManager.createValidatedServerMenu(
                machineMenu.id(), 70, serverEnv.inventory(), factory, new MachineLocator("crusher_guard", false));
        serverEnv.player().containerMenu = serverMenu;
        MachineTransferSession serverSession = (MachineTransferSession) serverMenu.get(TRANSFER_KEY).orElseThrow();

        // 1. Valid C2S action succeeds
        SyncActionC2SPayload.handleServer(
                new SyncActionC2SPayload(70, "transfer_req", ISyncCodec.INT.toBytes(1)),
                stubPayloadContext(serverEnv.player()));
        assertEquals("OK:crusher_guard:req#1", serverHolder.serverResult.get());
        assertFalse(serverSession.disposed.get());

        // 2. Block broken / chunk unloaded -> stillValid becomes false; incoming C2S action is rejected and closes menu
        serverHolder.valid = false;
        SyncActionC2SPayload.handleServer(
                new SyncActionC2SPayload(70, "transfer_req", ISyncCodec.INT.toBytes(2)),
                stubPayloadContext(serverEnv.player()));
        assertEquals("OK:crusher_guard:req#1", serverHolder.serverResult.get(), "Stale C2S request must be rejected");
        assertTrue(serverEnv.player().closeContainerCalled);
        assertTrue(serverMenu.isSessionEnded());
        assertTrue(serverSession.disposed.get());

        // 3. Client side: late S2C packet arriving after session ended or after opening a new menu is ignored
        PlayerEnv clientEnv = createPlayerEnv(true);
        RegistryFriendlyByteBuf bufA = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("crusher_guard", false), bufA);
        ModAMachineMenu clientMenuA = ETMenus.fromNetwork(machineMenu.id(), 70, clientEnv.inventory(), bufA);
        clientEnv.player().containerMenu = clientMenuA;
        MachineTransferSession clientSessionA = (MachineTransferSession) clientMenuA.get(TRANSFER_KEY).orElseThrow();

        // End session A while opening a new menu B with containerId 71
        RegistryFriendlyByteBuf bufB = newBuf();
        ETUIManager.writeOpenPayload(factory, new MachineLocator("crusher_guard", false), bufB);
        ModAMachineMenu clientMenuB = ETMenus.fromNetwork(machineMenu.id(), 71, clientEnv.inventory(), bufB);
        clientEnv.player().containerMenu = clientMenuB;
        MachineTransferSession clientSessionB = (MachineTransferSession) clientMenuB.get(TRANSFER_KEY).orElseThrow();

        // Late S2C packet for containerId 70 arrives -> touches neither ended session A nor active session B
        SyncValueS2CPayload.handleClient(
                new SyncValueS2CPayload(70, "transfer_res", ISyncCodec.STRING.toBytes("LATE_RESULT")),
                stubPayloadContext(clientEnv.player()));
        assertTrue(clientSessionA.receivedResults.isEmpty());
        assertTrue(clientSessionB.receivedResults.isEmpty());

        // Even if session B already ended while still referenced on player, late packet for 71 is ignored
        clientMenuB.endSession(clientEnv.player());
        SyncValueS2CPayload.handleClient(
                new SyncValueS2CPayload(71, "transfer_res", ISyncCodec.STRING.toBytes("POST_END_RESULT")),
                stubPayloadContext(clientEnv.player()));
        assertTrue(clientSessionB.receivedResults.isEmpty());
    }

    // =========================================================================
    // Acceptance 7: Fast-fail validation & actionable error messages
    // =========================================================================

    @Test
    void invalidRegistrationsKeysTypesUnboundContextsAndMismatchedFactoriesFailWithClearMessages() {
        // 1. Primitive type in ETMenuKey
        IllegalArgumentException primEx = assertThrows(IllegalArgumentException.class, () ->
                ETMenuKey.create(Identifier.fromNamespaceAndPath("testmod", "bad_int"), int.class));
        assertTrue(primEx.getMessage().contains("bad_int"));

        // 2. Standalone unbound legacy ETUIContext rejects set() instead of silently black-holing data
        SyncManager dummySync = new SyncManager(false, new ISyncTransport() {
            @Override public void sendToClient(String key, byte[] payload) {}
            @Override public void sendToServer(String key, byte[] payload) {}
        });
        ETUIContext.ISlotRegistrar noopSlots = new ETUIContext.ISlotRegistrar() {
            @Override public <S extends Slot> S addGroupedSlot(S slot, String groupName) { return slot; }
            @Override public ETSlot addNamedSlot(String key, ETSlot slot, String groupName) { return slot; }
            @Override public ETSlot getOrCreateSlot(String key, java.util.function.Supplier<ETSlot> f, String g) { return f.get(); }
            @Override public void addPlayerInventorySlots(Inventory playerInventory) {}
        };
        ETUIContext<String> unboundCtx = new ETUIContext<>("d", null, null, false, dummySync, noopSlots);
        assertEquals(Optional.empty(), unboundCtx.get(UNMOUNTED_CAPABILITY_KEY));
        IllegalStateException unboundEx = assertThrows(IllegalStateException.class, () ->
                unboundCtx.set(UNMOUNTED_CAPABILITY_KEY, "lost_value"));
        assertTrue(unboundEx.getMessage().contains("endlesstech:diagnostics"));

        // 3. Bound data store: wrong runtime value type (via raw cast) & duplicate key / duplicate id binding
        ETUIContext.IMenuDataAccess standaloneStore = ETUIContext.createStandaloneDataAccess();
        ETUIContext<String> boundCtx = new ETUIContext<>(
                "d", null, null, false, dummySync, noopSlots, ETUIContext.IMenuHooks.NOOP, standaloneStore);

        @SuppressWarnings({"rawtypes", "unchecked"})
        ETMenuKey rawKey = UNMOUNTED_CAPABILITY_KEY;
        IllegalArgumentException badTypeEx = assertThrows(IllegalArgumentException.class, () ->
                boundCtx.set(rawKey, 12345));
        assertTrue(badTypeEx.getMessage().contains("endlesstech:diagnostics"));

        boundCtx.set(UNMOUNTED_CAPABILITY_KEY, "ok_v1");
        assertEquals(Optional.of("ok_v1"), boundCtx.get(UNMOUNTED_CAPABILITY_KEY));

        assertThrows(IllegalStateException.class, () ->
                boundCtx.set(UNMOUNTED_CAPABILITY_KEY, "duplicate_same_key"));

        ETMenuKey<String> collidingIdKey =
                ETMenuKey.create(UNMOUNTED_CAPABILITY_KEY.id(), String.class);
        assertThrows(IllegalStateException.class, () ->
                boundCtx.set(collidingIdKey, "duplicate_same_id"));

        // 4. Duplicate menu registration ID (including built-in etlib:dynamic_ui)
        IEventBus bus = BusBuilder.builder().build();
        assertThrows(IllegalArgumentException.class, () ->
                ETMenus.register(bus, ETMenus.DEFAULT_DYNAMIC_MENU_ID, ModAMachineMenu::new));

        Identifier dupId = Identifier.fromNamespaceAndPath("testmod", "dup_menu");
        ETMenus.register(bus, dupId, ModAMachineMenu::new);
        registeredMenuIds.add(dupId);
        IllegalArgumentException dupMenuEx = assertThrows(IllegalArgumentException.class, () ->
                ETMenus.register(bus, dupId, ModBMachineMenu::new));
        assertTrue(dupMenuEx.getMessage().contains("testmod:dup_menu"));

        // 5. Accessing unbound ETMenuHandle before RegisterEvent binds MenuType
        ETMenuHandle<?> unboundHandle = Objects.requireNonNull(ETMenus.handle(dupId));
        assertFalse(unboundHandle.isBound());
        IllegalStateException unboundTypeEx = assertThrows(IllegalStateException.class, unboundHandle::get);
        assertTrue(unboundTypeEx.getMessage().contains("testmod:dup_menu"));

        // 6. Unknown menu ID when opening
        TestMachineUIFactory validFactory = registerTestFactory(
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("testmod", "valid_factory")));
        TestMachineHolder holder = new TestMachineHolder("dev1", "SMELTING");
        validFactory.putHolder(holder, new TestMachineHolder("dev1", "SMELTING"));

        IllegalArgumentException unknownMenuEx = assertThrows(IllegalArgumentException.class, () ->
                ETUIManager.validateOpenRequest(
                        Identifier.fromNamespaceAndPath("testmod", "non_existent_menu"),
                        validFactory,
                        new MachineLocator("dev1", false)));
        assertTrue(unknownMenuEx.getMessage().contains("testmod:non_existent_menu"));

        // 7. Unregistered factory & mismatched factory rejected by RestrictedFactoryMenu.supportsFactory
        TestMachineUIFactory unregisteredFactory =
                new TestMachineUIFactory(Identifier.fromNamespaceAndPath("testmod", "unregistered_factory"));
        assertThrows(IllegalStateException.class, () ->
                ETUIManager.validateOpenRequest(
                        ETMenus.DEFAULT_DYNAMIC_MENU_ID,
                        unregisteredFactory,
                        new MachineLocator("dev1", false)));

        ETMenuHandle<RestrictedFactoryMenu> restrictedMenu = registerAndBindTestMenu(
                Identifier.fromNamespaceAndPath("testmod", "restricted_menu"), RestrictedFactoryMenu::new);
        PlayerEnv env = createPlayerEnv(false);
        IllegalArgumentException rejectedFactoryEx = assertThrows(IllegalArgumentException.class, () ->
                ETUIManager.createValidatedServerMenu(
                        restrictedMenu.id(), 99, env.inventory(), validFactory, new MachineLocator("dev1", false)));
        assertTrue(rejectedFactoryEx.getMessage().contains("testmod:restricted_menu"));
        assertTrue(rejectedFactoryEx.getMessage().contains("testmod:valid_factory"));

        // 8. Client receiving unknown factory ID over network fails with both menuId and factoryId
        RegistryFriendlyByteBuf badBuf = newBuf();
        badBuf.writeIdentifier(Identifier.fromNamespaceAndPath("testmod", "missing_on_client"));
        PlayerEnv clientEnv = createPlayerEnv(true);
        IllegalStateException missingClientFactoryEx = assertThrows(IllegalStateException.class, () ->
                ETMenus.fromNetwork(restrictedMenu.id(), 100, clientEnv.inventory(), badBuf));
        assertTrue(missingClientFactoryEx.getMessage().contains("testmod:missing_on_client"));
        assertTrue(missingClientFactoryEx.getMessage().contains("testmod:restricted_menu"));
    }
}
