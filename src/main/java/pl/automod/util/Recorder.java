package pl.automod.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.slot.Slot;
import pl.automod.bot.BotController;
import pl.automod.config.ModConfig;
import pl.automod.mixin.HandledScreenAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Nagrywa kolejność klikanych slotów w GUI sklepu/naprawy (konfigurator). */
public final class Recorder {
    private Recorder() {}
    public static boolean active;
    private static List<Integer> slots = new ArrayList<>();
    private static Consumer<List<Integer>> done;
    private static String command;
    private static long startTick;
    private static boolean sent, wasOpen;

    public static void start(String cmd, Consumer<List<Integer>> callback) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (BotController.enabled) { Msg.warn("Zatrzymaj bota przed nagrywaniem slotów."); return; }
        active = true; slots = new ArrayList<>(); done = callback; command = cmd;
        startTick = BotController.ticks; sent = false; wasOpen = false;
        c.setScreen(null);
        Msg.info("Nagrywanie: wysyłam /" + cmd + ". Klikaj sloty jak zwykle, a na końcu zamknij okno (ESC).");
    }

    public static void cancel() { active = false; }

    public static void onClick(Screen screen, int button) {
        if (!active || button != 0 || !(screen instanceof HandledScreen<?>)) return;
        Slot f = ((HandledScreenAccessor) (Object) screen).automod$getFocusedSlot();
        if (f != null) { slots.add(f.id); Msg.info("Zapisano slot " + f.id); }
    }

    public static void tick(MinecraftClient c) {
        if (!active) return;
        ClientPlayerEntity p = c.player;
        if (p == null) { active = false; return; }
        if (!sent && BotController.ticks - startTick >= 10) { CommandGate.send(c, command); sent = true; }
        boolean open = p.currentScreenHandler != p.playerScreenHandler;
        if (open) wasOpen = true;
        else if (wasOpen) {
            active = false;
            done.accept(new ArrayList<>(slots));
            ModConfig.save();
            Msg.info("Zapisano ścieżkę slotów: " + slots);
        } else if (BotController.ticks - startTick > 400) {
            active = false;
            Msg.warn("Nagrywanie anulowane: GUI nie otworzyło się.");
        }
    }
}
