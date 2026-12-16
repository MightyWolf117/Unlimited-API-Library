package com.unlimited.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.unlimited.client.handler.ViewmodelConfigHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;

/**
 * Interactive first-person weapon viewmodel &amp; recoil tuning screen.
 * <p>
 * Keeps a compact left-side dock so the player can see their held weapon on the right side
 * of the viewport in real time, drag directly in the open preview area to adjust height/horizontal
 * offset, scroll to adjust depth, and trigger simulated recoil &amp; reload previews.
 */
public class WeaponViewmodelScreen extends Screen {

    private static final int SIDEBAR_X = 10;
    private static final int SIDEBAR_Y = 12;
    private static final int SIDEBAR_W = 216;

    private final @Nullable Screen parent;
    private final List<ConfigSlider> sliders = new ArrayList<>();

    private boolean draggingCanvas = false;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private float dragStartX;
    private float dragStartY;

    /**
     * Constructs the viewmodel &amp; recoil adjustment screen.
     *
     * @param parent previous screen to return to when closed (may be {@code null})
     */
    public WeaponViewmodelScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.unlimited.viewmodel.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        this.sliders.clear();

        WeaponViewmodelSettings s = ViewmodelConfigHandler.getGlobalSettings();
        int sliderW = SIDEBAR_W - 14;
        int x = SIDEBAR_X + 7;
        int y = SIDEBAR_Y + 22;
        int rowStep = 20;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getOffsetY(), WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET),
                v -> s.setOffsetY(fromNorm(v, WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET)),
                v -> Component.translatable("gui.unlimited.viewmodel.height", formatMeters(s.getOffsetY())));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getOffsetX(), WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET),
                v -> s.setOffsetX(fromNorm(v, WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET)),
                v -> Component.translatable("gui.unlimited.viewmodel.offset_x", formatMeters(s.getOffsetX())));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getOffsetZ(), WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET),
                v -> s.setOffsetZ(fromNorm(v, WeaponViewmodelSettings.MIN_OFFSET, WeaponViewmodelSettings.MAX_OFFSET)),
                v -> Component.translatable("gui.unlimited.viewmodel.depth", formatMeters(s.getOffsetZ())));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getPitchDeg(), WeaponViewmodelSettings.MIN_ANGLE_DEG, WeaponViewmodelSettings.MAX_ANGLE_DEG),
                v -> s.setPitchDeg(Math.round(fromNorm(v, WeaponViewmodelSettings.MIN_ANGLE_DEG, WeaponViewmodelSettings.MAX_ANGLE_DEG))),
                v -> Component.translatable("gui.unlimited.viewmodel.pitch", String.format(Locale.ROOT, "%.0f°", s.getPitchDeg())));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getScale(), WeaponViewmodelSettings.MIN_SCALE, WeaponViewmodelSettings.MAX_SCALE),
                v -> s.setScale(stepped(fromNorm(v, WeaponViewmodelSettings.MIN_SCALE, WeaponViewmodelSettings.MAX_SCALE), 0.05F)),
                v -> Component.translatable("gui.unlimited.viewmodel.scale", String.format(Locale.ROOT, "%.0f%%", s.getScale() * 100.0F)));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getRecoilKickMultiplier(), WeaponViewmodelSettings.MIN_RECOIL_KICK, WeaponViewmodelSettings.MAX_RECOIL_KICK),
                v -> s.setRecoilKickMultiplier(stepped(fromNorm(v, WeaponViewmodelSettings.MIN_RECOIL_KICK, WeaponViewmodelSettings.MAX_RECOIL_KICK), 0.05F)),
                v -> Component.translatable("gui.unlimited.viewmodel.recoil_kick", String.format(Locale.ROOT, "%.0f%%", s.getRecoilKickMultiplier() * 100.0F)));
        y += rowStep;

        addSlider(x, y, sliderW,
                () -> toNorm(s.getRecoilDropAmount(), WeaponViewmodelSettings.MIN_RECOIL_DROP, WeaponViewmodelSettings.MAX_RECOIL_DROP),
                v -> s.setRecoilDropAmount(stepped(fromNorm(v, WeaponViewmodelSettings.MIN_RECOIL_DROP, WeaponViewmodelSettings.MAX_RECOIL_DROP), 0.01F)),
                v -> Component.translatable("gui.unlimited.viewmodel.recoil_drop", formatMeters(s.getRecoilDropAmount())));
        y += rowStep + 4;

        int halfW = (sliderW - 4) / 2;
        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.viewmodel.test_recoil"),
                b -> ViewmodelConfigHandler.triggerPreviewRecoil()
        ).bounds(x, y, halfW, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.viewmodel.test_reload"),
                b -> ViewmodelConfigHandler.triggerPreviewReload()
        ).bounds(x + halfW + 4, y, halfW, 18).build());
        y += 22;

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.hud_editor.reset_all"),
                b -> {
                    ViewmodelConfigHandler.resetAll();
                    syncAllSliders();
                }
        ).bounds(x, y, halfW, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.unlimited.hud_editor.done"),
                b -> this.onClose()
        ).bounds(x + halfW + 4, y, halfW, 18).build());
    }

    private void addSlider(
            int x,
            int y,
            int width,
            DoubleSupplier getter,
            DoubleConsumer setter,
            Function<Double, Component> labeler
    ) {
        ConfigSlider slider = new ConfigSlider(x, y, width, 18, getter, setter, labeler);
        this.sliders.add(slider);
        this.addRenderableWidget(slider);
    }

    private void syncAllSliders() {
        for (int i = 0; i < this.sliders.size(); i++) {
            this.sliders.get(i).sync();
        }
    }

    @Override
    public void onClose() {
        ViewmodelConfigHandler.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !isInsideSidebar(event.x(), event.y())) {
            this.setFocused(null);
            WeaponViewmodelSettings s = ViewmodelConfigHandler.getGlobalSettings();
            this.draggingCanvas = true;
            this.dragStartMouseX = event.x();
            this.dragStartMouseY = event.y();
            this.dragStartX = s.getOffsetX();
            this.dragStartY = s.getOffsetY();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.draggingCanvas && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            WeaponViewmodelSettings s = ViewmodelConfigHandler.getGlobalSettings();
            float deltaX = (float) ((event.x() - this.dragStartMouseX) / Math.max(120.0D, this.width * 0.45D));
            float deltaY = (float) ((this.dragStartMouseY - event.y()) / Math.max(120.0D, this.height * 0.50D));
            s.setOffsetX(this.dragStartX + deltaX);
            s.setOffsetY(this.dragStartY + deltaY);
            syncAllSliders();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.draggingCanvas && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.draggingCanvas = false;
            ViewmodelConfigHandler.save();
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
            WeaponViewmodelSettings s = ViewmodelConfigHandler.getGlobalSettings();
            s.setOffsetZ(s.getOffsetZ() + (scrollY > 0.0D ? -0.02F : 0.02F));
            ViewmodelConfigHandler.save();
            syncAllSliders();
            return true;
        }
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // Subtle tint on left only so the player's actual 1st-person weapon stays crystal clear in-game
        g.fill(0, 0, SIDEBAR_X + SIDEBAR_W + 14, this.height, 0x88070B14);

        int dockH = 212;
        UiShapes.fillChamferedPanel(g, SIDEBAR_X, SIDEBAR_Y, SIDEBAR_W, dockH, 7.0F, 0xEB0D1628, 0xEB080E1B, 0xFF38BDF8);
        g.centeredText(this.font, this.title, SIDEBAR_X + SIDEBAR_W / 2, SIDEBAR_Y + 6, 0xFFFDE047);

        int rightAreaCenterX = (SIDEBAR_X + SIDEBAR_W + this.width) / 2;
        g.centeredText(
                this.font,
                Component.translatable("gui.unlimited.viewmodel.drag_hint"),
                rightAreaCenterX,
                14,
                0xCCE2E8F0
        );

        // If player is holding an item & we are in menus without world rendering, show enlarged GUI item preview
        if (this.minecraft != null && this.minecraft.player != null && this.minecraft.level == null) {
            ItemStack held = this.minecraft.player.getMainHandItem();
            if (!held.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(rightAreaCenterX - 36.0F, this.height * 0.5F - 36.0F);
                g.pose().scale(4.5F, 4.5F);
                g.item(held, 0, 0);
                g.pose().popMatrix();
            }
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private static boolean isInsideSidebar(double x, double y) {
        return x >= SIDEBAR_X && x <= SIDEBAR_X + SIDEBAR_W && y >= SIDEBAR_Y && y <= SIDEBAR_Y + 216;
    }

    private static double toNorm(float val, float min, float max) {
        return Math.clamp((val - min) / Math.max(1.0E-4F, max - min), 0.0D, 1.0D);
    }

    private static float fromNorm(double norm, float min, float max) {
        return min + (float) Math.clamp(norm, 0.0D, 1.0D) * (max - min);
    }

    private static float stepped(float v, float step) {
        return Math.round(v / step) * step;
    }

    private static String formatMeters(float v) {
        return String.format(Locale.ROOT, "%+.2f", v);
    }

    private static final class ConfigSlider extends AbstractSliderButton {
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final Function<Double, Component> labeler;

        private ConfigSlider(
                int x,
                int y,
                int width,
                int height,
                DoubleSupplier getter,
                DoubleConsumer setter,
                Function<Double, Component> labeler
        ) {
            super(x, y, width, height, Component.empty(), getter.getAsDouble());
            this.getter = getter;
            this.setter = setter;
            this.labeler = labeler;
            updateMessage();
        }

        private void sync() {
            this.value = this.getter.getAsDouble();
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(this.labeler.apply(this.value));
        }

        @Override
        protected void applyValue() {
            this.setter.accept(this.value);
            updateMessage();
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            ViewmodelConfigHandler.save();
        }
    }
}
