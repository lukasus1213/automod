package pl.automod.util;

import net.minecraft.client.MinecraftClient;
import pl.automod.bot.BotController;

/** Zapobiega wielokrotnemu wysyłaniu komend w krótkim czasie. */
public final class CommandGate {
    private CommandGate() {}
    private static long last = -1000;
    private static final int MIN_GAP_TICKS = 40;

    public static boolean ready() { return BotController.ticks - last >= MIN_GAP_TICKS; }

    public static void send(MinecraftClient c, String cmd) {
        if (c.getNetworkHandler() == null) return;
        cmd = cmd.trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        if (cmd.isEmpty()) return;
        last = BotController.ticks;
        c.getNetworkHandler().sendChatCommand(cmd);
    }
}
