package pl.automod.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import pl.automod.bot.BotController;
import pl.automod.config.ModConfig;
import pl.automod.util.InvUtil;
import pl.automod.util.Recorder;
import pl.automod.util.Stats;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static pl.automod.gui.Widgets.*;

public class AutoModScreen extends Screen {
    private static final int W = 480, H = 300, SIDE = 104;
    private static final String[] TABS = {"Dashboard", "Auto Mining", "Auto Sell", "Auto Food", "Auto Repair", "Settings"};
    private static final String[][] ORES = {
            {"Diamond Ore", "minecraft:diamond_ore"}, {"Deepslate Diamond", "minecraft:deepslate_diamond_ore"},
            {"Gold Ore", "minecraft:gold_ore"}, {"Deepslate Gold", "minecraft:deepslate_gold_ore"},
            {"Iron Ore", "minecraft:iron_ore"}, {"Deepslate Iron", "minecraft:deepslate_iron_ore"},
            {"Coal Ore", "minecraft:coal_ore"}, {"Copper Ore", "minecraft:copper_ore"},
            {"Redstone Ore", "minecraft:redstone_ore"}, {"Lapis Ore", "minecraft:lapis_ore"},
            {"Emerald Ore", "minecraft:emerald_ore"}, {"Ancient Debris", "minecraft:ancient_debris"}};
    private static final String[][] FOODS = {
            {"Cooked Beef", "minecraft:cooked_beef"}, {"Cooked Porkchop", "minecraft:cooked_porkchop"},
            {"Cooked Mutton", "minecraft:cooked_mutton"}, {"Cooked Chicken", "minecraft:cooked_chicken"},
            {"Cooked Cod", "minecraft:cooked_cod"}, {"Cooked Salmon", "minecraft:cooked_salmon"},
            {"Bread", "minecraft:bread"}, {"Baked Potato", "minecraft:baked_potato"},
            {"Golden Carrot", "minecraft:golden_carrot"}, {"Carrot", "minecraft:carrot"},
            {"Apple", "minecraft:apple"}, {"Pumpkin Pie", "minecraft:pumpkin_pie"}};

    private static int tab = 0, sellPage = 0;
    private int px, py, cx, cy, cw;
    private boolean pending;
    private final List<Object[]> labels = new ArrayList<>();

    public AutoModScreen() { super(Text.literal("Advanced Auto Miner")); }

    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        px = (width - W) / 2; py = (height - H) / 2;
        cx = px + SIDE + 12; cy = py + 40; cw = W - SIDE - 24;
        labels.clear();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addDrawableChild(new Btn(px + 8, py + 44 + i * 26, SIDE - 16, 22, TABS[i],
                    i == tab ? ACC : GRAY, () -> { tab = idx; sellPage = 0; pending = true; }));
        }
        switch (tab) {
            case 0 -> buildDashboard();
            case 1 -> buildMining();
            case 2 -> buildSell();
            case 3 -> buildFood();
            case 4 -> buildRepair();
            default -> buildSettings();
        }
    }

    // ---------- helpers ----------
    private Toggle tog(int x, int y, int w, String l, java.util.function.BooleanSupplier g, Consumer<Boolean> s) {
        return addDrawableChild(new Toggle(x, y, w, 20, l, g, s));
    }
    private Step step(int x, int y, int w, String l, java.util.function.IntSupplier g, java.util.function.IntConsumer s, int mn, int mx, int st) {
        return addDrawableChild(new Step(x, y, w, 20, l, g, s, mn, mx, st));
    }
    private Btn btn(int x, int y, int w, int h, String l, int col, Runnable r) {
        return addDrawableChild(new Btn(x, y, w, h, l, col, r));
    }
    private TextFieldWidget field(int x, int y, int w, String init, Consumer<String> onChange) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.empty());
        f.setMaxLength(500);
        f.setText(init);
        f.setChangedListener(onChange);
        return addDrawableChild(f);
    }
    private void lab(int x, int y, String t) { labels.add(new Object[]{x, y, t}); }

    private static boolean has(List<String> l, String id) {
        for (String s : l) if (ModConfig.norm(s).equals(id)) return true;
        return false;
    }
    private static void setIn(List<String> l, String id, boolean on) {
        l.removeIf(s -> ModConfig.norm(s).equals(id));
        if (on) l.add(id);
    }
    private static List<Integer> parseSlots(String s) {
        List<Integer> r = new ArrayList<>();
        for (String t : s.split("[,; ]+")) {
            try { if (!t.isBlank()) r.add(Integer.parseInt(t.trim())); } catch (NumberFormatException ignored) {}
        }
        return r;
    }
    private static String join(List<Integer> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) { if (i > 0) sb.append(","); sb.append(l.get(i)); }
        return sb.toString();
    }

    // ---------- tabs ----------
    private void buildDashboard() {
        int y = py + H - 36, w = (cw - 8) / 3;
        btn(cx, y, w, 24, "START", ACC, BotController::start);
        btn(cx + w + 4, y, w, 24, "STOP", GRAY, () -> BotController.stop("zatrzymano w GUI"));
        btn(cx + 2 * (w + 4), y, w, 24, "EMERGENCY STOP", RED, BotController::emergencyStop);
    }

    private void buildMining() {
        ModConfig cfg = ModConfig.I;
        int half = cw / 2 - 2;
        for (int i = 0; i < ORES.length; i++) {
            final String id = ORES[i][1];
            tog(cx + (i % 2) * (half + 4), cy + (i / 2) * 22, half, ORES[i][0],
                    () -> has(cfg.ores, id), v -> setIn(cfg.ores, id, v));
        }
        int y = cy + 6 * 22 + 6;
        step(cx, y, half, "Promień", () -> cfg.radius, v -> cfg.radius = v, 4, 64, 4);
        tog(cx + half + 4, y, half, "Tylko odsłonięte", () -> cfg.onlyExposed, v -> cfg.onlyExposed = v);
        tog(cx, y + 22, half, "Kopanie włączone", () -> cfg.miningEnabled, v -> cfg.miningEnabled = v);
    }

    private void buildSell() {
        ModConfig cfg = ModConfig.I;
        int half = cw / 2 - 2;
        tog(cx, cy - 4, half, "Auto Sell", () -> cfg.sellEnabled, v -> cfg.sellEnabled = v);
        tog(cx + half + 4, cy - 4, half, "Sprzedaj gdy pełny", () -> cfg.sellOnFull, v -> cfg.sellOnFull = v);
        lab(cx, cy + 24, "Komenda:");
        field(cx + 48, cy + 20, 70, cfg.sellCommand, s -> cfg.sellCommand = s);
        lab(cx + 124, cy + 24, "Tytuł GUI:");
        field(cx + 180, cy + 20, 80, cfg.shopTitle, s -> cfg.shopTitle = s);
        step(cx + 266, cy + 19, cw - 266, "Opóźn.", () -> cfg.clickDelay, v -> cfg.clickDelay = v, 2, 100, 2);

        int per = 4, total = cfg.sellEntries.size(), pages = (total + per - 1) / per;
        sellPage = Math.max(0, Math.min(sellPage, pages - 1));
        for (int k = 0; k < per; k++) {
            int idx = sellPage * per + k;
            if (idx >= total) break;
            ModConfig.SellEntry e = cfg.sellEntries.get(idx);
            int ry = cy + 46 + k * 22;
            tog(cx, ry, 112, e.item.replace("minecraft:", ""), () -> e.enabled, v -> e.enabled = v);
            step(cx + 116, ry, 92, ">=", () -> e.threshold, v -> e.threshold = v, 1, 2304, 8);
            field(cx + 212, ry + 1, 66, join(e.slots), s -> e.slots = parseSlots(s));
            btn(cx + 282, ry, 60, 20, "Nagraj", GRAY, () ->
                    Recorder.start(cfg.sellCommand, l -> e.slots = new ArrayList<>(l)));
        }
        int by = cy + 46 + per * 22 + 2;
        btn(cx, by, 22, 18, "<", GRAY, () -> { sellPage--; pending = true; });
        btn(cx + 26, by, 22, 18, ">", GRAY, () -> { sellPage++; pending = true; });
        lab(cx + 54, by + 5, "Strona " + (sellPage + 1) + "/" + pages);
        btn(cx + cw - 110, by, 110, 18, "Sprzedaj teraz", ACC, () -> {
            MinecraftClient.getInstance().setScreen(null);
            BotController.startOneShot(BotController.SELL);
        });
        lab(cx, by + 24, "Chronione:");
        field(cx + 54, by + 20, cw - 54, String.join(",", cfg.protectedItems), s -> {
            cfg.protectedItems = new ArrayList<>();
            for (String t : s.split(",")) if (!t.isBlank()) cfg.protectedItems.add(ModConfig.norm(t));
        });
    }

    private void buildFood() {
        ModConfig cfg = ModConfig.I;
        int half = cw / 2 - 2;
        tog(cx, cy - 4, half, "Auto Food", () -> cfg.foodEnabled, v -> cfg.foodEnabled = v);
        step(cx + half + 4, cy - 4, half, "Próg głodu", () -> cfg.hungerThreshold, v -> cfg.hungerThreshold = v, 1, 19, 1);
        tog(cx, cy + 20, half, "Stop gdy brak jedzenia", () -> cfg.stopWhenNoFood, v -> cfg.stopWhenNoFood = v);
        lab(cx + half + 8, cy + 26, "Puste = każde bezpieczne");
        for (int i = 0; i < FOODS.length; i++) {
            final String id = FOODS[i][1];
            tog(cx + (i % 2) * (half + 4), cy + 50 + (i / 2) * 22, half, FOODS[i][0],
                    () -> has(cfg.allowedFood, id), v -> setIn(cfg.allowedFood, id, v));
        }
    }

    private void buildRepair() {
        ModConfig cfg = ModConfig.I;
        int half = cw / 2 - 2;
        tog(cx, cy - 4, half, "Auto Repair", () -> cfg.repairEnabled, v -> cfg.repairEnabled = v);
        step(cx + half + 4, cy - 4, half, "Próg %", () -> cfg.repairPercent, v -> cfg.repairPercent = v, 5, 95, 5);
        lab(cx, cy + 30, "Komenda:");
        field(cx + 50, cy + 26, 100, cfg.repairCommand, s -> cfg.repairCommand = s);
        lab(cx + 160, cy + 30, "Tytuł GUI:");
        field(cx + 216, cy + 26, cw - 216, cfg.repairTitle, s -> cfg.repairTitle = s);
        lab(cx, cy + 56, "Sloty:");
        field(cx + 50, cy + 52, 150, join(cfg.repairSlots), s -> cfg.repairSlots = parseSlots(s));
        btn(cx + 206, cy + 52, 90, 18, "Nagraj sloty", GRAY, () ->
                Recorder.start(cfg.repairCommand, l -> cfg.repairSlots = new ArrayList<>(l)));
        lab(cx, cy + 82, "Sloty puste = komenda naprawia bez GUI. Weryfikacja: wytrzymałość kilofa");
        lab(cx, cy + 94, "musi wzrosnąć. 3 nieudane próby = powiadomienie i dłuższa przerwa.");
    }

    private void buildSettings() {
        ModConfig cfg = ModConfig.I;
        step(cx, cy - 4, cw / 2, "Min. zdrowie", () -> cfg.minHealth, v -> cfg.minHealth = v, 1, 19, 1);
        btn(cx, cy + 24, 110, 22, "Zapisz config", ACC, ModConfig::save);
        btn(cx + 116, cy + 24, 110, 22, "Przeładuj", GRAY, () -> { ModConfig.load(); pending = true; });
        lab(cx, cy + 62, "RIGHT SHIFT – GUI | END – EMERGENCY STOP (zmiana w Opcje > Sterowanie)");
        lab(cx, cy + 76, "Ręczne przejęcie: wciśnij WASD/Spację – bot się zatrzyma.");
        lab(cx, cy + 90, "Plik: config/automod.json | Log sprzedaży: config/automod-sell.log");
    }

    // ---------- rendering ----------
    @Override
    public void renderBackground(DrawContext c, int mx, int my, float d) {
        if (pending) { pending = false; clearChildren(); init(); }
        c.fill(0, 0, width, height, 0x90000000);
        rrect(c, px, py, W, H, 10, 0xF00E1115);
        rrect(c, px + 6, py + 6, SIDE - 4, H - 12, 8, BG);
        rrect(c, px + SIDE + 4, py + 6, W - SIDE - 10, H - 12, 8, BG);
        c.drawText(textRenderer, "AUTO MINER", px + 14, py + 16, ACC, true);
        boolean on = BotController.enabled;
        c.fill(px + 14, py + 30, px + 20, py + 36, on ? ACC : RED);
        c.drawText(textRenderer, BotController.status(), px + 26, py + 29, TXT, false);
        c.drawText(textRenderer, TABS[tab], cx, py + 14, ACC, true);

        for (Object[] l : labels) c.drawText(textRenderer, (String) l[2], (int) l[0], (int) l[1], MUTED, false);

        if (tab == 0) drawDashboard(c);
        if (tab == 2) {
            List<String> log = Stats.lastLog(3);
            int y = py + H - 40;
            for (int i = 0; i < log.size(); i++) {
                String s = log.get(i);
                if (textRenderer.getWidth(s) > cw) s = textRenderer.trimToWidth(s, cw - 6) + "…";
                c.drawText(textRenderer, s, cx, y + i * 10 - 10, MUTED, false);
            }
            c.drawText(textRenderer, "Sprzedane: " + Stats.sold, cx + cw - 80, py + 16, TXT, false);
        }
    }

    private void drawDashboard(DrawContext c) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        String food = "-", dur = "-", inv = "-";
        if (p != null) {
            food = p.getHungerManager().getFoodLevel() + "/20";
            int idx = InvUtil.findBestPickaxe(p, null, 1);
            if (idx >= 0) {
                ItemStack s = p.getInventory().getStack(idx);
                dur = InvUtil.percent(s) + "% (" + InvUtil.remaining(s) + "/" + s.getMaxDamage() + ")";
            } else dur = "brak kilofa";
            inv = InvUtil.usedSlots(p) + "/36";
        }
        String[][] rows = {
                {"Status bota", BotController.status()},
                {"Aktualna czynność", BotController.action()},
                {"Kopana ruda", Stats.currentOre},
                {"Głód", food},
                {"Wytrzymałość kilofa", dur},
                {"Zapełnienie ekwipunku", inv},
                {"Zebrane surowce (wykopane rudy)", String.valueOf(Stats.mined)},
                {"Sprzedane przedmioty", String.valueOf(Stats.sold)}};
        for (int i = 0; i < rows.length; i++) {
            int y = cy - 4 + i * 22;
            rrect(c, cx, y, cw, 20, 4, ROW);
            c.drawText(textRenderer, rows[i][0], cx + 8, y + 6, MUTED, false);
            String v = rows[i][1];
            c.drawText(textRenderer, v, cx + cw - 8 - textRenderer.getWidth(v), y + 6, i == 0 && BotController.enabled ? ACC : TXT, false);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT && !(getFocused() instanceof TextFieldWidget)) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() { ModConfig.save(); }
}
