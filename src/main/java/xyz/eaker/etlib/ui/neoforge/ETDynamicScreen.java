package xyz.eaker.etlib.ui.neoforge;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import xyz.eaker.etlib.api.ui.ETContainerScreen;
import xyz.eaker.etlib.api.ui.ETMenus;
import xyz.eaker.etlib.api.ui.ETUI;
import xyz.eaker.etlib.neoforge.ETLibClientMod;
import xyz.eaker.etlib.ui.core.UIElement;
import xyz.eaker.etlib.ui.render.UITheme;

/**
 * Generic {@link ETContainerScreen} automatically bound to {@code etlib:dynamic_ui} and any
 * custom {@link ETDynamicMenu} subclass registered via {@link ETMenus#register} by
 * {@link ETLibClientMod}. Renders the {@link UIElement} tree built by {@link ETDynamicMenu}.
 *
 * @param <M> concrete {@link ETDynamicMenu} type
 */
public class ETDynamicScreen<M extends ETDynamicMenu> extends ETContainerScreen<M> {

    public ETDynamicScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected UIElement buildUI() {
        UIElement root = menu.builtUI();
        return root != null ? root : ETUI.column();
    }

    @Override
    protected void init() {
        super.init();
        UITheme theme = menu.theme();
        if (theme != null && this.uiRoot != null) {
            this.uiRoot.setTheme(theme);
        }
    }
}
