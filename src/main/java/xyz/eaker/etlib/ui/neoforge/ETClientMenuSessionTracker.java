package xyz.eaker.etlib.ui.neoforge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import xyz.eaker.etlib.api.ui.ETMenu;

/**
 * Tracks active client-side {@link ETMenu} sessions so session-end cleanup runs deterministically
 * even when {@code AbstractContainerScreen.removed()} already fired earlier while switching to a
 * recipe viewer screen (e.g. JIV) or when the client disconnects / leaves the world.
 *
 * <p>Intentionally free of {@code Dist.CLIENT}-only class references so common code and headless
 * unit tests can exercise all session transitions without loading client rendering classes.
 */
public final class ETClientMenuSessionTracker {

    private static final Set<ETMenu> ACTIVE_CLIENT_MENUS =
            Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

    private ETClientMenuSessionTracker() {}

    /**
     * Registers a newly created client {@link ETMenu} session and terminates any previous active
     * client {@link ETMenu} session belonging to the same player.
     */
    public static void track(ETMenu menu) {
        if (menu == null || menu.isSessionEnded()) {
            return;
        }
        List<ETMenu> replaced = new ArrayList<>();
        synchronized (ACTIVE_CLIENT_MENUS) {
            for (ETMenu existing : ACTIVE_CLIENT_MENUS) {
                if (existing != menu && existing.player() == menu.player()) {
                    replaced.add(existing);
                }
            }
            replaced.forEach(ACTIVE_CLIENT_MENUS::remove);
            ACTIVE_CLIENT_MENUS.add(menu);
        }
        for (ETMenu oldMenu : replaced) {
            oldMenu.endSession(oldMenu.player());
        }
    }

    /**
     * Removes {@code menu} from the active tracker set without triggering callbacks (called by
     * {@link ETMenu#endSession(Player)}).
     */
    public static void untrack(ETMenu menu) {
        if (menu != null) {
            ACTIVE_CLIENT_MENUS.remove(menu);
        }
    }

    /**
     * Sweeps tracked client menus against the current local player and their active
     * {@code containerMenu}, ending any session whose container is no longer active.
     */
    public static void sweepActiveSessions(Player currentClientPlayer) {
        if (ACTIVE_CLIENT_MENUS.isEmpty()) {
            return;
        }
        List<ETMenu> expired = new ArrayList<>();
        synchronized (ACTIVE_CLIENT_MENUS) {
            for (ETMenu menu : ACTIVE_CLIENT_MENUS) {
                if (currentClientPlayer == null
                        || menu.player() != currentClientPlayer
                        || currentClientPlayer.containerMenu != menu) {
                    expired.add(menu);
                }
            }
            expired.forEach(ACTIVE_CLIENT_MENUS::remove);
        }
        for (ETMenu menu : expired) {
            menu.endSession(menu.player());
        }
    }

    /**
     * Immediately terminates all tracked client menu sessions (invoked on client logout / disconnect).
     */
    public static void endAllSessions() {
        if (ACTIVE_CLIENT_MENUS.isEmpty()) {
            return;
        }
        List<ETMenu> snapshot;
        synchronized (ACTIVE_CLIENT_MENUS) {
            snapshot = new ArrayList<>(ACTIVE_CLIENT_MENUS);
            ACTIVE_CLIENT_MENUS.clear();
        }
        for (ETMenu menu : snapshot) {
            menu.endSession(menu.player());
        }
    }

    /**
     * Returns the number of currently tracked active client menu sessions (primarily for tests).
     */
    public static int trackedCount() {
        return ACTIVE_CLIENT_MENUS.size();
    }
}
