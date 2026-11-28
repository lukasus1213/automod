package pl.automod.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class Msg {
    private Msg() {}
    public static void info(String s) { send("§a[AutoMod] §f" + s); }
    public static void warn(String s) { send("§c[AutoMod] §e" + s); }
    private static void send(String s) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player != null) c.player.sendMessage(Text.literal(s), false);
    }
}
