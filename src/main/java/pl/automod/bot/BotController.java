package pl.automod.bot;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import pl.automod.config.ModConfig;
import pl.automod.util.Msg;
import pl.automod.util.Nav;
import pl.automod.util.Recorder;

import java.util.ArrayList;
import java.util.List;

/** Maszyna stanów: Food > Repair > Sell > Mining. Jedno zadanie naraz. */
public final class BotController {
    private BotController() {}

    public static final FoodTask FOOD = new FoodTask();
    public static final RepairTask REPAIR = new RepairTask();
    public static final SellTask SELL = new SellTask();
    public static final MiningTask MINING = new MiningTask();

    public static boolean enabled = false;
    public static long ticks = 0;
    private static long startTick = 0;
    private static BotTask current;
    private static BotTask oneShot;

    public static String status() { return enabled ? "DZIAŁA" : "ZATRZYMANY"; }
    public static String action() { return !enabled ? "-" : (current == null ? "Oczekiwanie" : current.action()); }

    public static void start() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;
        if (enabled) { Msg.info("Bot już działa."); return; }
        current = null; oneShot = null; enabled = true; startTick = ticks;
        Nav.reset();
        Msg.info("Bot uruchomiony. Przejęcie sterowania: dowolny klawisz ruchu, END lub /automod stop.");
    }

    public static void startOneShot(BotTask t) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;
        if (enabled) { if (t == SELL) SELL.forced = true; Msg.info("Wymuszono sprzedaż przy następnej okazji."); return; }
        if (t == SELL) SELL.forced = true;
        current = null; oneShot = t; enabled = true; startTick = ticks;
        Nav.reset();
    }

    private static void abort() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (current != null) current.cancel(c);
        current = null; oneShot = null; enabled = false;
        Nav.releaseKeys(c);
    }

    public static void stop(String why) {
        if (!enabled) return;
        abort();
        Msg.info("Zatrzymano: " + why);
    }

    public static void emergencyStop() {
        MinecraftClient c = MinecraftClient.getInstance();
        abort();
        Recorder.cancel();
        if (c.player != null && c.player.currentScreenHandler != c.player.playerScreenHandler)
            c.player.closeHandledScreen();
        Msg.warn("EMERGENCY STOP – wszystkie akcje przerwane.");
    }

    public static List<String> statusLines() {
        List<String> l = new ArrayList<>();
        l.add("Status: " + status());
        l.add("Akcja: " + action());
        l.add("Ruda: " + pl.automod.util.Stats.currentOre);
        l.add("Wykopane: " + pl.automod.util.Stats.mined + " | Sprzedane: " + pl.automod.util.Stats.sold);
        return l;
    }

    private static boolean manualInput(MinecraftClient c) {
        long handle = c.getWindow().getHandle();
        KeyBinding[] keys = {c.options.forwardKey, c.options.backKey, c.options.leftKey,
                c.options.rightKey, c.options.jumpKey};
        for (KeyBinding k : keys) {
            InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(k);
            if (key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(handle, key.getCode())) return true;
        }
        return false;
    }

    public static void tick(MinecraftClient c) {
        ticks++;
        if (!enabled) return;
        ClientPlayerEntity p = c.player;
        if (p == null || c.world == null || c.getNetworkHandler() == null || c.interactionManager == null) {
            abort();
            return;
        }
        if (p.isDead() || p.getHealth() <= ModConfig.I.minHealth) {
            stop("krytyczne zdrowie lub śmierć");
            return;
        }
        Screen s = c.currentScreen;
        if (s == null && ticks - startTick > 20 && manualInput(c)) {
            stop("ręczne przejęcie sterowania");
            return;
        }
        boolean container = p.currentScreenHandler != p.playerScreenHandler;
        boolean guiTask = current == REPAIR || current == SELL;
        if ((s != null && !container) || (container && !guiTask)) { // inne okno – pauza
            if (current == MINING || current == null || current == FOOD) Nav.releaseKeys(c);
            return;
        }

        if (oneShot != null) {
            if (current == null) { current = oneShot; current.start(c); }
        } else if (current == null || current == MINING) {
            BotTask next = null;
            for (BotTask t : new BotTask[]{FOOD, REPAIR, SELL}) {
                if (t.shouldStart(c)) { next = t; break; }
                if (!enabled) return;
            }
            if (next != null) {
                if (current != null) current.cancel(c);
                current = next;
                current.start(c);
            } else if (current == null && MINING.shouldStart(c)) {
                current = MINING;
                current.start(c);
            }
        }

        if (current != null && enabled) {
            BotTask t = current;
            TaskResult r = t.tick(c);
            if (!enabled) return;
            if (r != TaskResult.RUNNING) {
                current = null;
                if (oneShot == t) { abort(); Msg.info("Zadanie zakończone."); }
            }
        }
    }
}
