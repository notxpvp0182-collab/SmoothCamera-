package com.thenotx.smoothcamera.gui;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

/**
 * Native Minecraft-styled, fully responsive configuration screen.
 * Automatically adapts to window size, aspect ratio, and all GUI scales.
 */
public final class SmoothCameraScreen extends Screen {
    private static final int HEADER_HEIGHT = 32;
    private static final int FOOTER_HEIGHT = 36;
    private static final int ROW_HEIGHT = 24;
    private static final int CONTROL_HEIGHT = 20;

    private final Screen parent;
    private final SmoothCameraConfig config;
    private SettingsListWidget listWidget;

    public SmoothCameraScreen(Screen parent) {
        super(Text.translatable("smoothcamera.title"));
        this.parent = parent;
        this.config = SmoothCameraManager.getInstance().getConfig();
    }

    @Override
    protected void init() {
        int listHeight = Math.max(48, this.height - HEADER_HEIGHT - FOOTER_HEIGHT);
        int rowWidth = computeRowWidth();

        this.listWidget = new SettingsListWidget(this.client, this.width, listHeight, HEADER_HEIGHT, ROW_HEIGHT, rowWidth);
        populateEntries(rowWidth);
        this.addDrawableChild(this.listWidget);

        // Responsive footer buttons ("Reset Defaults" and "Done")
        int footerY = this.height - FOOTER_HEIGHT + (FOOTER_HEIGHT - CONTROL_HEIGHT) / 2;
        int gap = this.width < 260 ? 4 : 8;
        int maxPairWidth = Math.min(310, Math.max(160, this.width - 16));
        int buttonWidth = Math.max(76, (maxPairWidth - gap) / 2);
        int startX = (this.width - (buttonWidth * 2 + gap)) / 2;

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("smoothcamera.option.reset"), button -> {
            this.config.resetDefaults();
            this.config.save();
            SmoothCameraManager.getInstance().resetAll();
            this.clearAndInit();
        }).dimensions(startX, footerY, buttonWidth, CONTROL_HEIGHT).build());

        this.addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(startX + buttonWidth + gap, footerY, buttonWidth, CONTROL_HEIGHT).build());
    }

    private int computeRowWidth() {
        // Adapts cleanly from small screens / Auto GUI scale up to 4K
        int available = this.width - 24;
        return Math.max(150, Math.min(340, available));
    }

    private void populateEntries(int w) {
        // Master Toggle
        listWidget.addControl(createToggle("smoothcamera.option.master", config.enabled, val -> {
            config.enabled = val;
            if (!val) SmoothCameraManager.getInstance().resetAll();
        }, w));

        // --- Camera Rotation ---
        listWidget.addHeader("smoothcamera.section.rotation");
        listWidget.addControl(createToggle("smoothcamera.rotation.enabled", config.rotationEnabled, v -> config.rotationEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.rotation.horizontal", config.horizontalSmoothness, 0.0f, 0.95f, v -> config.horizontalSmoothness = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.rotation.vertical", config.verticalSmoothness, 0.0f, 0.95f, v -> config.verticalSmoothness = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.rotation.speed", config.rotationSpeed, 5.0f, 60.0f, v -> config.rotationSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));
        listWidget.addControl(createPercentSlider("smoothcamera.rotation.strength", config.interpolationStrength, 0.0f, 1.0f, v -> config.interpolationStrength = v, w));
        listWidget.addControl(createEasingCycle("smoothcamera.rotation.easing", config.rotationEasing, v -> config.rotationEasing = v, w));

        // --- Perspective (F5) ---
        listWidget.addHeader("smoothcamera.section.perspective");
        listWidget.addControl(createToggle("smoothcamera.perspective.enabled", config.perspectiveEnabled, v -> config.perspectiveEnabled = v, w));
        listWidget.addControl(createSecondsSlider("smoothcamera.perspective.duration", config.perspectiveDuration, 0.05f, 1.0f, v -> config.perspectiveDuration = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.perspective.smoothness", config.perspectiveSmoothness, 0.0f, 1.0f, v -> config.perspectiveSmoothness = v, w));
        listWidget.addControl(createEasingCycle("smoothcamera.perspective.easing", config.perspectiveEasing, v -> config.perspectiveEasing = v, w));

        // --- Teleport (Ender Pearl) ---
        listWidget.addHeader("smoothcamera.section.teleport");
        listWidget.addControl(createToggle("smoothcamera.teleport.enabled", config.enderPearlEnabled, v -> config.enderPearlEnabled = v, w));
        listWidget.addControl(createSecondsSlider("smoothcamera.teleport.duration", config.enderPearlDuration, 0.05f, 0.5f, v -> config.enderPearlDuration = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.teleport.smoothness", config.enderPearlSmoothness, 0.0f, 1.0f, v -> config.enderPearlSmoothness = v, w));
        listWidget.addControl(createEasingCycle("smoothcamera.teleport.easing", config.enderPearlEasing, v -> config.enderPearlEasing = v, w));

        // --- Movement ---
        listWidget.addHeader("smoothcamera.section.movement");
        listWidget.addControl(createToggle("smoothcamera.step.enabled", config.stepEnabled, v -> config.stepEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.step.smoothness", config.stepSmoothness, 0.0f, 0.95f, v -> config.stepSmoothness = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.step.speed", config.stepSpeed, 4.0f, 40.0f, v -> config.stepSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));

        listWidget.addControl(createToggle("smoothcamera.fov.enabled", config.sprintFovEnabled, v -> config.sprintFovEnabled = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.fov.speed", config.fovTransitionSpeed, 2.0f, 30.0f, v -> config.fovTransitionSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));
        listWidget.addControl(createPercentSlider("smoothcamera.fov.smoothness", config.fovSmoothness, 0.0f, 0.95f, v -> config.fovSmoothness = v, w));
        listWidget.addControl(createEasingCycle("smoothcamera.fov.easing", config.fovEasing, v -> config.fovEasing = v, w));

        // --- Visual ---
        listWidget.addHeader("smoothcamera.section.visual");
        listWidget.addControl(createToggle("smoothcamera.damage.enabled", config.damageCameraEnabled, v -> config.damageCameraEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.damage.smoothness", config.damageSmoothness, 0.0f, 0.95f, v -> config.damageSmoothness = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.damage.speed", config.damageSpeed, 4.0f, 40.0f, v -> config.damageSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));

        listWidget.addControl(createToggle("smoothcamera.shield.enabled", config.shieldAnimationEnabled, v -> config.shieldAnimationEnabled = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.shield.speed", config.shieldSpeed, 4.0f, 35.0f, v -> config.shieldSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));
        listWidget.addControl(createPercentSlider("smoothcamera.shield.smoothness", config.shieldSmoothness, 0.0f, 0.95f, v -> config.shieldSmoothness = v, w));

        listWidget.addControl(createToggle("smoothcamera.hand.enabled", config.handAnimationEnabled, v -> config.handAnimationEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.hand.smoothness", config.handSmoothness, 0.0f, 0.95f, v -> config.handSmoothness = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.hand.speed", config.handSpeed, 4.0f, 40.0f, v -> config.handSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));

        listWidget.addControl(createToggle("smoothcamera.bow.enabled", config.bowTransitionEnabled, v -> config.bowTransitionEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.bow.smoothness", config.bowSmoothness, 0.0f, 0.95f, v -> config.bowSmoothness = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.bow.speed", config.bowSpeed, 4.0f, 35.0f, v -> config.bowSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));

        listWidget.addControl(createToggle("smoothcamera.portal.enabled", config.portalTransitionEnabled, v -> config.portalTransitionEnabled = v, w));
        listWidget.addControl(createPercentSlider("smoothcamera.portal.smoothness", config.portalSmoothness, 0.0f, 0.95f, v -> config.portalSmoothness = v, w));

        listWidget.addControl(createToggle("smoothcamera.sleep.enabled", config.sleepWakeEnabled, v -> config.sleepWakeEnabled = v, w));
        listWidget.addControl(createValueSlider("smoothcamera.sleep.speed", config.sleepSpeed, 2.0f, 30.0f, v -> config.sleepSpeed = v, val -> String.format(Locale.ROOT, "%.0f", val), w));
        listWidget.addControl(createPercentSlider("smoothcamera.sleep.smoothness", config.sleepSmoothness, 0.0f, 0.95f, v -> config.sleepSmoothness = v, w));
        listWidget.addControl(createEasingCycle("smoothcamera.sleep.easing", config.sleepEasing, v -> config.sleepEasing = v, w));
    }

    private ClickableWidget createToggle(String key, boolean initial, Consumer<Boolean> setter, int width) {
        return CyclingButtonWidget.onOffBuilder(
                        Text.translatable("smoothcamera.option.on"),
                        Text.translatable("smoothcamera.option.off")
                )
                .initially(initial)
                .build(0, 0, width, CONTROL_HEIGHT, Text.translatable(key), (button, value) -> setter.accept(value));
    }

    private ClickableWidget createEasingCycle(String key, EasingMode initial, Consumer<EasingMode> setter, int width) {
        return CyclingButtonWidget.<EasingMode>builder(EasingMode::getDisplayName)
                .values(EasingMode.values())
                .initially(initial)
                .build(0, 0, width, CONTROL_HEIGHT, Text.translatable(key), (button, value) -> setter.accept(value));
    }

    private ClickableWidget createPercentSlider(String key, float initial, float min, float max, Consumer<Float> setter, int width) {
        return createValueSlider(key, initial, min, max, setter,
                val -> String.format(Locale.ROOT, "%d%%", Math.round(val * 100.0)), width);
    }

    private ClickableWidget createSecondsSlider(String key, float initial, float min, float max, Consumer<Float> setter, int width) {
        return createValueSlider(key, initial, min, max, setter,
                val -> String.format(Locale.ROOT, "%.2fs", val), width);
    }

    private ClickableWidget createValueSlider(String key, float initial, float min, float max,
                                              Consumer<Float> setter, DoubleFunction<String> formatter, int width) {
        return new FloatSliderWidget(0, 0, width, CONTROL_HEIGHT, Text.translatable(key), initial, min, max, setter, formatter);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        this.config.save();
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private static final class FloatSliderWidget extends SliderWidget {
        private final Text label;
        private final float min;
        private final float max;
        private final Consumer<Float> setter;
        private final DoubleFunction<String> formatter;

        FloatSliderWidget(int x, int y, int width, int height, Text label,
                          float initial, float min, float max,
                          Consumer<Float> setter, DoubleFunction<String> formatter) {
            super(x, y, width, height, Text.empty(), normalize(initial, min, max));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            this.formatter = formatter;
            updateMessage();
        }

        private static double normalize(float value, float min, float max) {
            if (max <= min) return 0.0;
            return Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
        }

        private float denormalize() {
            return (float) (this.min + this.value * (this.max - this.min));
        }

        @Override
        protected void updateMessage() {
            String formatted = this.formatter.apply(denormalize());
            this.setMessage(Text.empty().append(this.label).append(": ").append(formatted));
        }

        @Override
        protected void applyValue() {
            this.setter.accept(denormalize());
        }
    }

    /**
     * Native scrollable ElementListWidget for 1.21.11 Yarn (Widget-based Entry render signature).
     */
    private final class SettingsListWidget extends ElementListWidget<SettingsListWidget.Entry> {
        private final int rowWidth;

        SettingsListWidget(MinecraftClient client, int width, int height, int y, int itemHeight, int rowWidth) {
            super(client, width, height, y, itemHeight);
            this.rowWidth = rowWidth;
        }

        @Override
        public int getRowWidth() {
            return this.rowWidth;
        }

        void addHeader(String translationKey) {
            this.addEntry(new HeaderEntry(Text.translatable(translationKey)));
        }

        void addControl(ClickableWidget widget) {
            this.addEntry(new ControlEntry(widget));
        }

        abstract static class Entry extends ElementListWidget.Entry<Entry> {
        }

        final class HeaderEntry extends Entry {
            private final Text title;

            HeaderEntry(Text title) {
                this.title = title;
            }

            @Override
            public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
                int centerX = this.getX() + this.getWidth() / 2;
                int textY = this.getY() + (this.getHeight() - textRenderer.fontHeight) / 2 + 2;
                context.drawCenteredTextWithShadow(textRenderer, this.title, centerX, textY, 0xFFFFE066);
            }

            @Override
            public List<? extends Element> children() {
                return Collections.emptyList();
            }

            @Override
            public List<? extends Selectable> selectableChildren() {
                return Collections.emptyList();
            }
        }

        final class ControlEntry extends Entry {
            private final ClickableWidget widget;
            private final List<ClickableWidget> children;

            ControlEntry(ClickableWidget widget) {
                this.widget = widget;
                this.children = Collections.singletonList(widget);
            }

            @Override
            public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
                int targetWidth = Math.min(rowWidth, this.getWidth());
                this.widget.setWidth(targetWidth);
                this.widget.setX(this.getX() + (this.getWidth() - targetWidth) / 2);
                this.widget.setY(this.getY() + (this.getHeight() - CONTROL_HEIGHT) / 2);
                this.widget.render(context, mouseX, mouseY, deltaTicks);
            }

            @Override
            public List<? extends Element> children() {
                return this.children;
            }

            @Override
            public List<? extends Selectable> selectableChildren() {
                return this.children;
            }
        }
    }
}
