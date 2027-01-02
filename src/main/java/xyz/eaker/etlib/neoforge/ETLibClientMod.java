package xyz.eaker.etlib.neoforge;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import xyz.eaker.etlib.api.ui.ETClientOverlayManager;
import xyz.eaker.etlib.api.ui.ETMenuHandle;
import xyz.eaker.etlib.api.ui.ETMenus;
import xyz.eaker.etlib.api.ui.ETThemeConfig;
import xyz.eaker.etlib.api.ui.ETThemeConfigScreen;
import xyz.eaker.etlib.api.ui.ETThemeManager;
import xyz.eaker.etlib.ui.neoforge.ETClientMenuSessionTracker;
import xyz.eaker.etlib.ui.neoforge.ETDynamicScreen;

/**
 * Client-only mod entrypoint registering the theme reload listener, client theme config & screen,
 * global overlay host, client menu-session lifecycle listeners, and {@link ETDynamicScreen} bindings.
 */
@Mod(value = ETLibMod.MOD_ID, dist = Dist.CLIENT)
public class ETLibClientMod {

    public ETLibClientMod(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ETThemeConfig.SPEC);
        modContainer.registerExtensionPoint(
                IConfigScreenFactory.class,
                (container, parent) -> new ETThemeConfigScreen(parent)
        );
        modBus.addListener(ETThemeConfig::onConfigLoad);
        modBus.addListener(ETThemeConfig::onConfigReload);
        modBus.addListener(this::onAddReloadListeners);
        modBus.addListener(this::onRegisterMenuScreens);
        ETClientOverlayManager.registerEvents(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(this::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(this::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(this::onClientPlayerClone);
    }

    private void onAddReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(ETThemeManager.LISTENER_ID, ETThemeManager.INSTANCE);
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        ETMenus.forEachScreenBindableMenu(handle -> registerDynamicScreen(event, handle));
    }

    private static <M extends xyz.eaker.etlib.ui.neoforge.ETDynamicMenu> void registerDynamicScreen(
            RegisterMenuScreensEvent event,
            ETMenuHandle<M> handle
    ) {
        event.<M, ETDynamicScreen<M>>register(handle.get(), ETDynamicScreen::new);
    }

    private void onClientTickPost(ClientTickEvent.Post event) {
        ETClientMenuSessionTracker.sweepActiveSessions(Minecraft.getInstance().player);
    }

    private void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ETClientMenuSessionTracker.endAllSessions();
    }

    private void onClientPlayerClone(ClientPlayerNetworkEvent.Clone event) {
        ETClientMenuSessionTracker.sweepActiveSessions(event.getNewPlayer());
    }
}
