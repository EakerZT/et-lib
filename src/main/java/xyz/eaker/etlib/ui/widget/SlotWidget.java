package xyz.eaker.etlib.ui.widget;

import xyz.eaker.etlib.ui.core.Rect;
import xyz.eaker.etlib.ui.render.IUICanvas;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Visual placeholder for a Minecraft container Slot (18x18).
 * Can reference a menu slot either by integer {@code slotIndex} or by stable string {@code slotKey}.
 * Inherits {@link AbstractSlotWidget} so it supports underlay hint icons (e.g. battery/mold when empty)
 * rendered cleanly beneath the vanilla item stack, plus foreground overlays and optional custom
 * content rendering (e.g. encoded pattern output previews).
 */
public class SlotWidget extends AbstractSlotWidget {

    /**
     * Optional custom renderer for a non-empty backing container slot.
     * Returning {@code true} suppresses the default vanilla item rendering for that slot while
     * preserving vanilla slot interaction, hover highlight, and tooltips.
     */
    @FunctionalInterface
    public interface ContentRenderer {
        boolean render(IUICanvas canvas, Rect innerBounds, Object itemStack);
    }

    private final int slotIndex;
    private final String slotKey;
    private final String slotGroup;
    private BiConsumer<Integer, Integer> positionSyncCallback;
    private Supplier<Object> resourceSupplier;
    private ContentRenderer customItemRenderer;

    public SlotWidget(int slotIndex) {
        this(slotIndex, null, null);
    }

    public SlotWidget(int slotIndex, String slotGroup) {
        this(slotIndex, null, slotGroup);
    }

    public SlotWidget(String slotKey) {
        this(-1, slotKey, null);
    }

    public SlotWidget(String slotKey, String slotGroup) {
        this(-1, slotKey, slotGroup);
    }

    private SlotWidget(int slotIndex, String slotKey, String slotGroup) {
        this.slotIndex = slotIndex;
        this.slotKey = slotKey;
        this.slotGroup = slotGroup;
        // Vanilla AbstractContainerScreen already draws slot hover highlight for real container slots
        highlightOnHover(false);
    }

    public int slotIndex() {
        return slotIndex;
    }

    public String slotKey() {
        return slotKey;
    }

    public String slotGroup() {
        return slotGroup;
    }

    public SlotWidget onPositionSync(BiConsumer<Integer, Integer> callback) {
        this.positionSyncCallback = callback;
        return this;
    }

    /**
     * Sets an optional custom renderer invoked by {@code ETContainerScreen} when drawing a non-empty
     * backing container slot. Returning {@code true} replaces the default vanilla item draw.
     */
    public SlotWidget customItemRenderer(ContentRenderer renderer) {
        this.customItemRenderer = renderer;
        return this;
    }

    public ContentRenderer customItemRenderer() {
        return customItemRenderer;
    }

    /**
     * Wired automatically by {@code ETContainerScreen} so {@link #isSlotEmpty()} and
     * {@link #hoveredResource()} reflect the live backing {@code ETSlot}.
     */
    public SlotWidget bindResourceSupplier(Supplier<Object> resourceSupplier) {
        this.resourceSupplier = resourceSupplier;
        return this;
    }

    @Override
    public Object hoveredResource() {
        return resourceSupplier != null ? resourceSupplier.get() : null;
    }

    @Override
    protected void onLayout(int globalX, int globalY) {
        if (positionSyncCallback != null) {
            positionSyncCallback.accept(globalX + 1, globalY + 1);
        }
    }
}
