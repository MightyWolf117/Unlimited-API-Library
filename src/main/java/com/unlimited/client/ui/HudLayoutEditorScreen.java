package com.unlimited.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.unlimited.client.handler.HudLayoutHandler;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Interactive in-game and menu-accessible HUD Layout &amp; Scale Editor.
 * <p>
 * Allows users to drag any registered {@link IConfigurableHudOverlay} with the mouse,
 * adjust both global HUD scale and per-component scale via sliders or mouse wheel,
 * toggle component visibility, and persist all changes to disk.
 */
public class HudLayoutEditorScreen extends Screen {

    private static final float SNAP_THRESHOLD_PX = 4.5F;
    private static final double HIT_PADDING_PX = 4.0D;
    private static final int DOCK_HEIGHT = 54;

    private final @Nullable Screen parent;
    private @Nullable IConfigurableHudOverlay selectedOverlay;
    private boolean dockAtTop = true;

    private boolean dragging = false;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private double dragStartOffsetX;
    private double dragStartOffsetY;

    private boolean snappedX = false;
    private boolean snappedY = false;

    private AbstractSliderButton globalScaleSlider;
    private ElementScaleSlider elementScaleSlider;
    private Button toggleVisibleBtn;
    private Button resetSelectedBtn;

    /**
     * Constructs the HUD Layout Editor screen.
     *
     * @param parent screen to return to on close (may be {@code null})
     */
    public HudLayoutEditorScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.unlimited.hud_editor.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        List<IConfigurableHudOverlay> overlays = HudLayoutHandler.getOverlays();
        if (this.selectedOverlay == null && !overlays.isEmpty()) {
            this.selectedOverlay = overlays.get(0);
        }

        int dockW = getDockWidth();
        int dockX = getDockX(dockW);
        int dockY = getDockY();

        int halfW = (dockW - 12) / 2;
        this.globalScaleSlider = this.addRenderableWidget(
                HudLayoutHandler.createGlobalScaleSlider(dockX + 4, dockY + 15, halfW, 16)
        );
        this.elementScaleSlider = this.addRenderableWidget(
                new ElementScaleSlider(dockX + 8 + halfW, dockY + 15, halfW, 16)
        );

        int btnY = dockY + 34;
        int btnW = (dockW - 20) / 4;
        this.toggleVisibleBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (this.selectedOverlay != null && this.selectedOverlay.isToggleable()) {
                HudElementLayout layout = HudLayoutHandler.getLayout(this.selectedOverlay.getOverlayId());
                layout.setVisible(!layout.isVisible());
                HudLayoutHandler.save();
                refreshControls();
            }
        }).bounds(dockX + 4, btnY, btnW, 16).build());

        this.resetSelectedBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.hud_editor.reset_one"),
                b -> {
                    if (this.selectedOverlay != null) {
                        HudLayoutHandler.getLayout(this.selectedOverlay.getOverlayId()).reset();
                        HudLayoutHandler.save();
                        refreshControls();
                    }
                }
        ).bounds(dockX + 8 + btnW, btnY, btnW, 16).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.hud_editor.reset_all"),
                b -> {
                    HudLayoutHandler.resetAll();
                    this.rebuildWidgets();
                }
        ).bounds(dockX + 12 + btnW * 2, btnY, btnW, 16).build());

        int smallW = Math.max(40, btnW / 2 - 2);
        this.addRenderableWidget(Button.builder(
                Component.translatable(this.dockAtTop ? "gui.unlimited.hud_editor.dock_bottom" : "gui.unlimited.hud_editor.dock_top"),
                b -> {
                    this.dockAtTop = !this.dockAtTop;
                    this.rebuildWidgets();
                }
        ).bounds(dockX + 16 + btnW * 3, btnY, smallW, 16).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.hud_editor.done"),
                b -> this.onClose()
        ).bounds(dockX + 18 + btnW * 3 + smallW, btnY, btnW - smallW - 2, 16).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.viewmodel.open_button"),
                b -> {
                    if (this.minecraft != null) {
                        HudLayoutHandler.save();
                        this.minecraft.gui.setScreen(new WeaponViewmodelScreen(this));
                    }
                }
        ).bounds(8, 8, 108, 16).build());

        refreshControls();
    }

    private void refreshControls() {
        boolean hasSelection = this.selectedOverlay != null;
        if (this.elementScaleSlider != null) {
            this.elementScaleSlider.active = hasSelection && this.selectedOverlay.isResizable();
            this.elementScaleSlider.syncFromSelected();
        }
        if (this.toggleVisibleBtn != null) {
            this.toggleVisibleBtn.active = hasSelection && this.selectedOverlay.isToggleable();
            boolean vis = hasSelection && HudLayoutHandler.getLayout(this.selectedOverlay.getOverlayId()).isVisible();
            this.toggleVisibleBtn.setMessage(Component.translatable(
                    vis ? "gui.unlimited.hud_editor.visible_on" : "gui.unlimited.hud_editor.visible_off"
            ));
        }
        if (this.resetSelectedBtn != null) {
            this.resetSelectedBtn.active = hasSelection;
        }
    }

    @Override
    public void onClose() {
        HudLayoutHandler.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (isInsideDock(event.x(), event.y())) {
                return true;
            }
            IConfigurableHudOverlay hit = findOverlayAt(event.x(), event.y());
            if (hit != null) {
                this.setFocused(null);
                this.selectedOverlay = hit;
                refreshControls();
                if (hit.isMovable()) {
                    HudElementLayout layout = HudLayoutHandler.getLayout(hit.getOverlayId());
                    HudLayoutHandler.EffectiveBounds eb = HudLayoutHandler.computeEffectiveBounds(hit, this.width, this.height);
                    float baseOriginX = eb.base().x() + (eb.base().width() - eb.w()) * 0.5F;
                    float baseOriginY = eb.base().y() + (eb.base().height() - eb.h()) * 0.5F;
                    this.dragging = true;
                    this.dragStartMouseX = event.x();
                    this.dragStartMouseY = event.y();
                    this.dragStartOffsetX = eb.x() - baseOriginX;
                    this.dragStartOffsetY = eb.y() - baseOriginY;
                    layout.setOffsetX(this.dragStartOffsetX);
                    layout.setOffsetY(this.dragStartOffsetY);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging && this.selectedOverlay != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            HudElementLayout layout = HudLayoutHandler.getLayout(this.selectedOverlay.getOverlayId());
            double rawOffsetX = this.dragStartOffsetX + (event.x() - this.dragStartMouseX);
            double rawOffsetY = this.dragStartOffsetY + (event.y() - this.dragStartMouseY);

            float effScale = this.selectedOverlay.isResizable()
                    ? HudLayoutHandler.getGlobalHudScale() * layout.getScale()
                    : 1.0F;
            UiRect base = this.selectedOverlay.getDefaultBounds(this.width, this.height);
            float scaledW = base.width() * effScale;
            float scaledH = base.height() * effScale;

            float baseOriginX = base.x() + (base.width() - scaledW) * 0.5F;
            float baseOriginY = base.y() + (base.height() - scaledH) * 0.5F;

            // Center snap assist
            float centerX = baseOriginX + (float) rawOffsetX + scaledW * 0.5F;
            float centerY = baseOriginY + (float) rawOffsetY + scaledH * 0.5F;
            this.snappedX = Math.abs(centerX - this.width * 0.5F) <= SNAP_THRESHOLD_PX;
            this.snappedY = Math.abs(centerY - this.height * 0.5F) <= SNAP_THRESHOLD_PX;
            if (this.snappedX) {
                rawOffsetX = (this.width * 0.5F - scaledW * 0.5F) - baseOriginX;
            }
            if (this.snappedY) {
                rawOffsetY = (this.height * 0.5F - scaledH * 0.5F) - baseOriginY;
            }

            // Clamp offset so element never escapes screen bounds
            double minOx = -baseOriginX;
            double maxOx = Math.max(0.0F, this.width - scaledW) - baseOriginX;
            double minOy = -baseOriginY;
            double maxOy = Math.max(0.0F, this.height - scaledH) - baseOriginY;

            layout.setOffsetX(Math.clamp(rawOffsetX, minOx, maxOx));
            layout.setOffsetY(Math.clamp(rawOffsetY, minOy, maxOy));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.dragging = false;
            this.snappedX = false;
            this.snappedY = false;
            HudLayoutHandler.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        if (scrollY != 0.0D) {
            IConfigurableHudOverlay hovered = !isInsideDock(mouseX, mouseY) ? findOverlayAt(mouseX, mouseY) : null;
            IConfigurableHudOverlay target = hovered != null ? hovered : this.selectedOverlay;
            if (target != null && target.isResizable()) {
                this.selectedOverlay = target;
                HudElementLayout layout = HudLayoutHandler.getLayout(target.getOverlayId());
                float delta = scrollY > 0.0D ? 0.05F : -0.05F;
                layout.setScale(layout.getScale() + delta);
                HudLayoutHandler.save();
                refreshControls();
                return true;
            }
        }
        return false;
    }

    private @Nullable IConfigurableHudOverlay findOverlayAt(double mouseX, double mouseY) {
        List<IConfigurableHudOverlay> overlays = HudLayoutHandler.getOverlays();
        for (int i = overlays.size() - 1; i >= 0; i--) {
            IConfigurableHudOverlay overlay = overlays.get(i);
            HudLayoutHandler.EffectiveBounds eb = HudLayoutHandler.computeEffectiveBounds(overlay, this.width, this.height);
            if (eb.contains(mouseX, mouseY)) {
                return overlay;
            }
        }
        for (int i = overlays.size() - 1; i >= 0; i--) {
            IConfigurableHudOverlay overlay = overlays.get(i);
            HudLayoutHandler.EffectiveBounds eb = HudLayoutHandler.computeEffectiveBounds(overlay, this.width, this.height);
            if (mouseX >= eb.x() - HIT_PADDING_PX && mouseX <= eb.x() + eb.w() + HIT_PADDING_PX
                    && mouseY >= eb.y() - HIT_PADDING_PX && mouseY <= eb.y() + eb.h() + HIT_PADDING_PX) {
                return overlay;
            }
        }
        return null;
    }

    private int getDockWidth() {
        return Math.min(368, this.width - 16);
    }

    private int getDockX(int dockW) {
        return (this.width - dockW) / 2;
    }

    private int getDockY() {
        if (this.dockAtTop) {
            return Math.min(58, Math.max(8, this.height / 2 - DOCK_HEIGHT - 16));
        }
        return Math.max(8, this.height - DOCK_HEIGHT - 8);
    }

    private boolean isInsideDock(double x, double y) {
        int dockW = getDockWidth();
        int dockX = getDockX(dockW);
        int dockY = getDockY();
        return x >= dockX && x <= dockX + dockW && y >= dockY && y <= dockY + DOCK_HEIGHT;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // 1. Translucent dark backdrop + subtle alignment grid
        g.fill(0, 0, this.width, this.height, 0xA8070B14);
        drawAlignmentGrid(g);

        DeltaTracker dt = this.minecraft != null ? this.minecraft.getDeltaTracker() : DeltaTracker.ONE;
        List<IConfigurableHudOverlay> overlays = HudLayoutHandler.getOverlays();

        // 2. Render live previews of all configurable HUD overlays + interactive selection outlines
        for (IConfigurableHudOverlay overlay : overlays) {
            HudLayoutHandler.EffectiveBounds eb = HudLayoutHandler.computeEffectiveBounds(overlay, this.width, this.height);
            HudElementLayout layout = HudLayoutHandler.getLayout(overlay.getOverlayId());

            if (layout.isVisible()) {
                HudLayoutHandler.renderTransformed(overlay, g, dt, true);
            }

            boolean isSelected = overlay == this.selectedOverlay;
            boolean isHovered = eb.contains(mouseX, mouseY);
            int borderColor;
            if (isSelected) {
                borderColor = UiAnimator.lerpColor(0xFF38BDF8, 0xFFFACC15, UiAnimator.pulse01(2.0F));
            } else if (isHovered) {
                borderColor = 0xAA7DD3FC;
            } else {
                borderColor = layout.isVisible() ? 0x5594A3B8 : 0x55EF4444;
            }

            if (!layout.isVisible()) {
                UiShapes.fillChamferedPanel(g, eb.x(), eb.y(), eb.w(), eb.h(), 4.0F, 0x441E293B, 0x440F172A, borderColor);
            } else {
                float[] xs = {eb.x(), eb.x() + eb.w(), eb.x() + eb.w(), eb.x()};
                float[] ys = {eb.y(), eb.y(), eb.y() + eb.h(), eb.y() + eb.h()};
                UiShapes.strokePolygon(g, xs, ys, isSelected ? 1.5F : 1.0F, borderColor);
            }

            if (isSelected || isHovered) {
                String tag = overlay.getDisplayName().getString()
                        + String.format(Locale.ROOT, " (%.0f%%)", layout.getScale() * 100.0F)
                        + (layout.isVisible() ? "" : " [OFF]");
                int tagY = Math.max(4, Math.round(eb.y()) - 11);
                g.text(this.font, tag, Math.round(eb.x()), tagY, isSelected ? 0xFFFACC15 : 0xFFE2E8F0, true);
            }
        }

        if (overlays.isEmpty()) {
            g.centeredText(
                    this.font,
                    Component.translatable("gui.unlimited.hud_editor.empty"),
                    this.width / 2,
                    this.height / 2,
                    0xFF94A3B8
            );
        }

        // 3. Controls Dock
        int dockW = getDockWidth();
        int dockX = getDockX(dockW);
        int dockY = getDockY();
        UiShapes.fillChamferedPanel(g, dockX, dockY, dockW, DOCK_HEIGHT, 7.0F, 0xEB0D1628, 0xEB080E1B, 0xFF38BDF8);
        String headerTitle = this.selectedOverlay != null
                ? this.title.getString() + " — " + this.selectedOverlay.getDisplayName().getString()
                : this.title.getString();
        g.centeredText(this.font, headerTitle, this.width / 2, dockY + 4, 0xFFFDE047);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawAlignmentGrid(GuiGraphicsExtractor g) {
        int cx = this.width / 2;
        int cy = this.height / 2;
        UiShapes.drawLine(g, cx, 0, cx, this.height, this.snappedX ? 1.4F : 0.8F,
                this.snappedX ? 0xCC38BDF8 : 0x22FFFFFF, this.snappedX ? 0xCC38BDF8 : 0x22FFFFFF);
        UiShapes.drawLine(g, 0, cy, this.width, cy, this.snappedY ? 1.4F : 0.8F,
                this.snappedY ? 0xCC38BDF8 : 0x22FFFFFF, this.snappedY ? 0xCC38BDF8 : 0x22FFFFFF);
    }

    private final class ElementScaleSlider extends AbstractSliderButton {

        private ElementScaleSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), 0.5D);
        }

        private void syncFromSelected() {
            float scale = HudLayoutEditorScreen.this.selectedOverlay != null
                    ? HudLayoutHandler.getLayout(HudLayoutEditorScreen.this.selectedOverlay.getOverlayId()).getScale()
                    : 1.0F;
            this.value = HudLayoutHandler.scaleToNormalized(scale);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            float scale = HudLayoutHandler.normalizedToScale(this.value);
            setMessage(Component.translatable("gui.unlimited.hud_editor.element_scale",
                    String.format(Locale.ROOT, "%.0f%%", scale * 100.0F)));
        }

        @Override
        protected void applyValue() {
            if (HudLayoutEditorScreen.this.selectedOverlay != null) {
                HudElementLayout layout = HudLayoutHandler.getLayout(HudLayoutEditorScreen.this.selectedOverlay.getOverlayId());
                layout.setScale(HudLayoutHandler.normalizedToScale(this.value));
            }
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            HudLayoutHandler.save();
        }
    }
}
