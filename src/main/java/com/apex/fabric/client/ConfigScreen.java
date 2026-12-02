package com.apex.fabric.client;

import com.apex.core.VisualConfig;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** In-game editor for the eye effect, light trails and the Aura. Opened with K. */
public class ConfigScreen extends Screen {
    private static final int[][][] PRESETS = {
        // eye RGB, aura base RGB, aura tip RGB
        {{80, 200, 255}, {40, 120, 255}, {180, 230, 255}},     // Blue Lock blue
        {{255, 70, 70}, {220, 20, 40}, {255, 200, 120}},       // crimson
        {{255, 215, 80}, {255, 160, 20}, {255, 245, 190}},     // gold
        {{190, 100, 255}, {120, 30, 220}, {235, 190, 255}},    // violet
        {{90, 255, 150}, {20, 190, 90}, {200, 255, 220}},      // emerald
    };

    private final VisualConfig c = ClientState.LOCAL;
    private int tab = 0;
    private int presetIndex = 0;

    public ConfigScreen() {
        super(new LiteralText("Apex: внешний вид"));
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        int cx = this.width / 2;
        int left = cx - 155, right = cx + 5, w = 150;
        int y0 = 56, step = 22;

        this.addButton(new ButtonWidget(cx - 155, 22, 100, 20, new LiteralText(tab == 0 ? "§e[Глаза]" : "Глаза"), b -> switchTab(0)));
        this.addButton(new ButtonWidget(cx - 50, 22, 100, 20, new LiteralText(tab == 1 ? "§e[Аура]" : "Аура"), b -> switchTab(1)));

        if (tab == 0) {
            toggle(left, y0, w, "Глаза", () -> c.eyesOn, v -> c.eyesOn = v);
            toggle(left, y0 + step, w, "Всегда (не только в Потоке)", () -> c.eyesAlways, v -> c.eyesAlways = v);
            toggle(left, y0 + step * 2, w, "Следы света", () -> c.trailsOn, v -> c.trailsOn = v);
            slider(left, y0 + step * 3, w, "Расстояние", -30, 30, c.eyeX, v -> c.eyeX = v);
            slider(left, y0 + step * 4, w, "Высота", -30, 30, c.eyeY, v -> c.eyeY = v);
            slider(left, y0 + step * 5, w, "Размер %", 40, 200, c.eyeSize, v -> c.eyeSize = v);

            slider(right, y0, w, "Красный", 0, 255, c.eyeR, v -> c.eyeR = v);
            slider(right, y0 + step, w, "Зелёный", 0, 255, c.eyeG, v -> c.eyeG = v);
            slider(right, y0 + step * 2, w, "Синий", 0, 255, c.eyeB, v -> c.eyeB = v);
        } else {
            toggle(left, y0, w, "Аура", () -> c.auraOn, v -> c.auraOn = v);
            this.addButton(new ButtonWidget(left, y0 + step, w, 20,
                new LiteralText("Стиль: " + VisualConfig.STYLES[c.auraStyle]), b -> {
                    c.auraStyle = (c.auraStyle + 1) % VisualConfig.STYLES.length;
                    b.setMessage(new LiteralText("Стиль: " + VisualConfig.STYLES[c.auraStyle]));
                }));
            this.addButton(new ButtonWidget(left, y0 + step * 2, w, 20,
                new LiteralText("Когда: " + VisualConfig.MODES[c.auraMode]), b -> {
                    c.auraMode = (c.auraMode + 1) % VisualConfig.MODES.length;
                    b.setMessage(new LiteralText("Когда: " + VisualConfig.MODES[c.auraMode]));
                }));
            toggle(left, y0 + step * 3, w, "Видна другим", () -> c.auraShowOthers, v -> c.auraShowOthers = v);
            slider(left, y0 + step * 4, w, "Яркость %", 20, 200, c.auraIntensity, v -> c.auraIntensity = v);
            slider(left, y0 + step * 5, w, "Размер %", 50, 200, c.auraSize, v -> c.auraSize = v);

            slider(right, y0, w, "Основа: красный", 0, 255, c.aR, v -> c.aR = v);
            slider(right, y0 + step, w, "Основа: зелёный", 0, 255, c.aG, v -> c.aG = v);
            slider(right, y0 + step * 2, w, "Основа: синий", 0, 255, c.aB, v -> c.aB = v);
            slider(right, y0 + step * 3, w, "Кончик: красный", 0, 255, c.bR, v -> c.bR = v);
            slider(right, y0 + step * 4, w, "Кончик: зелёный", 0, 255, c.bG, v -> c.bG = v);
            slider(right, y0 + step * 5, w, "Кончик: синий", 0, 255, c.bB, v -> c.bB = v);
        }

        int by = this.height - 28;
        this.addButton(new ButtonWidget(cx - 155, by, 150, 20, new LiteralText("Пресет цвета"), b -> {
            int[][] p = PRESETS[presetIndex];
            presetIndex = (presetIndex + 1) % PRESETS.length;
            c.eyeR = p[0][0]; c.eyeG = p[0][1]; c.eyeB = p[0][2];
            c.aR = p[1][0]; c.aG = p[1][1]; c.aB = p[1][2];
            c.bR = p[2][0]; c.bG = p[2][1]; c.bB = p[2][2];
            this.init(this.client, this.width, this.height);
        }));
        this.addButton(new ButtonWidget(cx + 5, by, 150, 20, new LiteralText("Готово"), b -> this.onClose()));
    }

    private void switchTab(int t) {
        this.tab = t;
        this.init(this.client, this.width, this.height);
    }

    private void toggle(int x, int y, int w, String label, IntSupplier get, IntConsumer set) {
        this.addButton(new ButtonWidget(x, y, w, 20, new LiteralText(label + ": " + (get.getAsInt() == 1 ? "вкл" : "выкл")), b -> {
            set.accept(1 - get.getAsInt());
            b.setMessage(new LiteralText(label + ": " + (get.getAsInt() == 1 ? "вкл" : "выкл")));
        }));
    }

    private void slider(int x, int y, int w, String label, int min, int max, int cur, IntConsumer set) {
        this.addButton(new ValueSlider(x, y, w, 20, label, min, max, cur, set));
    }

    // ------------------------------------------------------------------ drawing / closing

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        this.renderBackground(matrices);
        drawCenteredText(matrices, this.textRenderer, "Apex: внешний вид", this.width / 2, 8, 0xFFFFFF);
        super.render(matrices, mouseX, mouseY, delta);

        int cx = this.width / 2;
        int sy = this.height - 52;
        if (tab == 0) {
            swatch(matrices, cx - 40, sy, c.eyeR, c.eyeG, c.eyeB);
            drawCenteredText(matrices, this.textRenderer, ClientState.S.hasFlow ? "Цвет глаз" : "Глаза откроются на 50 уровне",
                cx + 30, sy + 4, 0xAAAAAA);
        } else {
            swatch(matrices, cx - 60, sy, c.aR, c.aG, c.aB);
            swatch(matrices, cx - 36, sy, c.bR, c.bG, c.bB);
            drawCenteredText(matrices, this.textRenderer, ClientState.S.hasAura ? "Основа / кончик" : "Аура откроется на 100 уровне",
                cx + 40, sy + 4, 0xAAAAAA);
        }
    }

    private void swatch(MatrixStack ms, int x, int y, int r, int g, int b) {
        fill(ms, x - 1, y - 1, x + 21, y + 17, 0xFFFFFFFF);
        fill(ms, x, y, x + 20, y + 16, 0xFF000000 | (r << 16) | (g << 8) | b);
    }

    @Override
    public void onClose() {
        ClientConfigIO.save();
        ApexClient.sendConfig();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ slider widget

    private static final class ValueSlider extends SliderWidget {
        private final String label;
        private final int min, max;
        private final IntConsumer onChange;

        ValueSlider(int x, int y, int w, int h, String label, int min, int max, int cur, IntConsumer onChange) {
            super(x, y, w, h, LiteralText.EMPTY, (cur - min) / (double) (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.onChange = onChange;
            this.updateMessage();
        }

        private int current() {
            return min + (int) Math.round(this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(new LiteralText(label + ": " + current()));
        }

        @Override
        protected void applyValue() {
            onChange.accept(current());
        }
    }
}
