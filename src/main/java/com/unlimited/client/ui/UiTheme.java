package com.unlimited.client.ui;

import com.unlimited.api.sanitization.VanillaSanitizer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Reusable visual styling theme for Unlimited frames, panels, and windows.
 *
 * @param backgroundColor  panel fill ARGB color
 * @param borderOuterColor outer border ARGB color
 * @param borderInnerColor inner highlight border ARGB color
 * @param headerColor      header strip ARGB color
 * @param titleColor       header title text ARGB color
 * @param textColor        body text ARGB color
 * @param accentColor      accent/progress fill ARGB color
 */
public record UiTheme(
        int backgroundColor,
        int borderOuterColor,
        int borderInnerColor,
        int headerColor,
        int titleColor,
        int textColor,
        int accentColor
) {

    /** Classic dark vanilla-aligned slate theme. */
    public static final UiTheme VANILLA_DARK = new UiTheme(
            0xE618181C, 0xFF0A0A0C, 0xFF3E3E48, 0xFF23232A, 0xFFF8FAFC, 0xFFCBD5E1, 0xFF38BDF8
    );

    /** Silver-gothic arcane theme. */
    public static final UiTheme ARCANE_SLATE = new UiTheme(
            0xEB11131A, 0xFF090B10, 0xFF475569, 0xFF1E293B, 0xFFFDE047, 0xFFE2E8F0, 0xFFA855F7
    );

    /** Classic light inventory-style panel theme. */
    public static final UiTheme CLEAN_LIGHT = new UiTheme(
            0xFFC6C6C6, 0xFF373737, 0xFFFFFFFF, 0xFFAEAEAE, 0xFF202020, 0xFF404040, 0xFF2E7D32
    );

    /**
     * Normalizes all theme colors to valid ARGB integers.
     */
    public UiTheme {
        backgroundColor = VanillaSanitizer.colorArgb(backgroundColor, 0xE618181C);
        borderOuterColor = VanillaSanitizer.colorArgb(borderOuterColor, 0xFF0A0A0C);
        borderInnerColor = VanillaSanitizer.colorArgb(borderInnerColor, 0xFF3E3E48);
        headerColor = VanillaSanitizer.colorArgb(headerColor, 0xFF23232A);
        titleColor = VanillaSanitizer.colorArgb(titleColor, 0xFFF8FAFC);
        textColor = VanillaSanitizer.colorArgb(textColor, 0xFFCBD5E1);
        accentColor = VanillaSanitizer.colorArgb(accentColor, 0xFF38BDF8);
    }

    /**
     * Draws a framed rectangular panel using this theme.
     *
     * @param graphics graphics context
     * @param bounds   panel bounds
     */
    public void drawFramedBox(GuiGraphicsExtractor graphics, UiRect bounds) {
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), this.backgroundColor);
        graphics.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), this.borderOuterColor);
        if (bounds.width() > 2 && bounds.height() > 2) {
            graphics.outline(bounds.x() + 1, bounds.y() + 1, bounds.width() - 2, bounds.height() - 2, this.borderInnerColor);
        }
    }

    /**
     * Draws a framed panel with a styled title header strip.
     *
     * @param graphics     graphics context
     * @param font         text font
     * @param bounds       panel bounds
     * @param title        optional header title (may be {@code null})
     * @param headerHeight height of the header strip in pixels
     */
    public void drawHeaderBox(GuiGraphicsExtractor graphics, Font font, UiRect bounds, Component title, int headerHeight) {
        drawFramedBox(graphics, bounds);
        if (headerHeight > 0 && bounds.width() > 4 && bounds.height() > headerHeight + 2) {
            graphics.fill(bounds.x() + 2, bounds.y() + 2, bounds.right() - 2, bounds.y() + 2 + headerHeight, this.headerColor);
            if (title != null && font != null) {
                graphics.centeredText(font, title, bounds.centerX(), bounds.y() + 2 + Math.max(1, (headerHeight - 8) / 2), this.titleColor);
            }
        }
    }

    /**
     * Draws a horizontal progress bar within {@code bounds} using {@code ratio} clamped to {@code [0, 1]}.
     *
     * @param graphics graphics context
     * @param bounds   bar bounds
     * @param ratio    fill ratio {@code 0..1}
     */
    public void drawProgressBar(GuiGraphicsExtractor graphics, UiRect bounds, float ratio) {
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        float clamped = VanillaSanitizer.clampFinite(ratio, 0.0F, 1.0F, 0.0F);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), this.borderOuterColor);
        int fillW = Math.round(bounds.width() * clamped);
        if (fillW > 0) {
            graphics.fill(bounds.x(), bounds.y(), bounds.x() + fillW, bounds.bottom(), this.accentColor);
        }
        graphics.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), this.borderInnerColor);
    }
}
