package pl.automod.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import pl.automod.bot.TaskResult;

import java.util.List;

/** Wysyła komendę, czeka na GUI, klika zadane sloty po kolei i zamyka okno. */
public final class GuiSequence {
    private enum S { CLOSE_OLD, SEND, WAIT_OPEN, CLICK, CLOSE }

    private final String command;
    private final List<Integer> slots;
    private final String title;
    private final int delay;
    private S s = S.CLOSE_OLD;
    private int i = 0, timer = 0, waited = 0;
    public String error;

    public GuiSequence(String command, List<Integer> slots, String titleContains, int delay) {
        this.command = command;
        this.slots = slots;
        this.title = titleContains == null ? "" : titleContains.trim().toLowerCase();
        this.delay = delay;
    }

    private TaskResult fail(MinecraftClient c, String msg) {
        error = msg;
        ClientPlayerEntity p = c.player;
        if (p != null && p.currentScreenHandler != p.playerScreenHandler) p.closeHandledScreen();
        return TaskResult.FAILED;
    }

    public void abort(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        if (p != null && p.currentScreenHandler != p.playerScreenHandler) p.closeHandledScreen();
    }

    public TaskResult tick(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        if (p == null || c.interactionManager == null) return TaskResult.FAILED;
        if (timer > 0) { timer--; return TaskResult.RUNNING; }
        boolean open = p.currentScreenHandler != p.playerScreenHandler;

        switch (s) {
            case CLOSE_OLD -> {
                if (open) { p.closeHandledScreen(); timer = 6; }
                s = S.SEND;
            }
            case SEND -> {
                if (command == null || command.isBlank()) return fail(c, "Brak komendy w konfiguracji");
                if (!CommandGate.ready()) return TaskResult.RUNNING;
                CommandGate.send(c, command);
                waited = 0;
                if (slots.isEmpty()) { timer = 30; s = S.CLOSE; } else s = S.WAIT_OPEN;
            }
            case WAIT_OPEN -> {
                waited++;
                if (open && c.currentScreen instanceof HandledScreen<?> hs) {
                    String t = hs.getTitle().getString().toLowerCase();
                    if (!title.isEmpty() && !t.contains(title))
                        return fail(c, "GUI nierozpoznane (tytuł: \"" + hs.getTitle().getString() + "\")");
                    timer = 6; i = 0; s = S.CLICK;
                } else if (waited > 120) {
                    return fail(c, "GUI nie otworzyło się po komendzie /" + command);
                }
            }
            case CLICK -> {
                if (!open) return fail(c, "GUI zamknięte przed końcem klikania");
                ScreenHandler h = p.currentScreenHandler;
                int slot = slots.get(i);
                if (slot < 0 || slot >= h.slots.size())
                    return fail(c, "Slot " + slot + " poza zakresem GUI (" + h.slots.size() + ")");
                c.interactionManager.clickSlot(h.syncId, slot, 0, SlotActionType.PICKUP, p);
                i++;
                if (i < slots.size()) timer = delay;
                else { timer = delay + 15; s = S.CLOSE; }
            }
            case CLOSE -> {
                if (open) p.closeHandledScreen();
                return TaskResult.DONE;
            }
        }
        return TaskResult.RUNNING;
    }
}
