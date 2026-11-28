package pl.automod.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class Widgets {
    private Widgets() {}

    public static final int ACC = 0xFF2ECC71, BG = 0xFF171B21, ROW = 0xFF1E232B, ROW_H = 0xFF272D37,
            TXT = 0xFFE6E6E6, MUTED = 0xFF8A93A0, RED = 0xFFE74C3C, GRAY = 0xFF2A303A;

    private static TextRenderer tr() { return MinecraftClient.getInstance().textRenderer; }

    public static void rrect(DrawContext c, int x, int y, int w, int h, int r, int col) {
        r = Math.min(r, Math.min(w, h) / 2);
        c.fill(x, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) {
            int d = (int) Math.round(r - Math.sqrt((double) r * r - (double) (r - i) * (r - i)));
            c.fill(x + d, y + i, x + w - d, y + i + 1, col);
            c.fill(x + d, y + h - 1 - i, x + w - d, y + h - i, col);
        }
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private abstract static class Base extends ClickableWidget {
        Base(int x, int y, int w, int h) { super(x, y, w, h, Text.empty()); }
        @Override protected void appendClickableNarrations(NarrationMessageBuilder b) {}
    }

    /** Animowany przełącznik ON/OFF. */
    public static class Toggle extends Base {
        private final String label; private final BooleanSupplier get; private final Consumer<Boolean> set;
        private float anim;
        public Toggle(int x, int y, int w, int h, String label, BooleanSupplier get, Consumer<Boolean> set) {
            super(x, y, w, h); this.label = label; this.get = get; this.set = set; this.anim = get.getAsBoolean() ? 1f : 0f;
        }
        @Override public void onClick(double mx, double my) { set.accept(!get.getAsBoolean()); }
        @Override protected void renderWidget(DrawContext c, int mx, int my, float d) {
            anim += ((get.getAsBoolean() ? 1f : 0f) - anim) * 0.25f;
            rrect(c, getX(), getY(), width, height, 4, isHovered() ? ROW_H : ROW);
            c.drawText(tr(), label, getX() + 6, getY() + (height - 8) / 2, TXT, false);
            int pw = 28, ph = 12, px = getX() + width - pw - 6, py = getY() + (height - ph) / 2;
            rrect(c, px, py, pw, ph, 6, lerp(0xFF454C57, ACC, anim));
            rrect(c, px + 2 + (int) ((pw - ph) * anim), py + 2, ph - 4, ph - 4, 4, 0xFFFFFFFF);
        }
    }

    public static class Btn extends Base {
        private final String label; private final int color; private final Runnable action;
        public Btn(int x, int y, int w, int h, String label, int color, Runnable action) {
            super(x, y, w, h); this.label = label; this.color = color; this.action = action;
        }
        @Override public void onClick(double mx, double my) { action.run(); }
        @Override protected void renderWidget(DrawContext c, int mx, int my, float d) {
            rrect(c, getX(), getY(), width, height, 5, isHovered() ? lerp(color, 0xFFFFFFFF, 0.15f) : color);
            int tw = tr().getWidth(label);
            c.drawText(tr(), label, getX() + (width - tw) / 2, getY() + (height - 8) / 2, 0xFFFFFFFF, false);
        }
    }

    /** Stepper: etykieta po lewej, [-] wartość [+] po prawej (Shift = x5). */
    public static class Step extends Base {
        private final String label; private final IntSupplier get; private final IntConsumer set;
        private final int min, max, step;
        public Step(int x, int y, int w, int h, String label, IntSupplier get, IntConsumer set, int min, int max, int step) {
            super(x, y, w, h); this.label = label; this.get = get; this.set = set; this.min = min; this.max = max; this.step = step;
        }
        private int minusX() { return getX() + width - 70; }
        private int plusX() { return getX() + width - 18; }
        @Override public void onClick(double mx, double my) {
            int amt = step * (Screen.hasShiftDown() ? 5 : 1);
            int v = get.getAsInt();
            if (mx >= minusX() && mx < minusX() + 16) v -= amt;
            else if (mx >= plusX() && mx < plusX() + 16) v += amt;
            else return;
            set.accept(Math.max(min, Math.min(max, v)));
        }
        @Override protected void renderWidget(DrawContext c, int mx, int my, float d) {
            rrect(c, getX(), getY(), width, height, 4, ROW);
            c.drawText(tr(), label, getX() + 6, getY() + (height - 8) / 2, TXT, false);
            int ty = getY() + (height - 8) / 2;
            rrect(c, minusX(), getY() + 2, 16, height - 4, 3, GRAY);
            rrect(c, plusX(), getY() + 2, 16, height - 4, 3, GRAY);
            c.drawText(tr(), "-", minusX() + 6, ty, TXT, false);
            c.drawText(tr(), "+", plusX() + 5, ty, TXT, false);
            String v = String.valueOf(get.getAsInt());
            c.drawText(tr(), v, minusX() + 16 + (36 - tr().getWidth(v)) / 2, ty, ACC, false);
        }
    }
}
