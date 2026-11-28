package pl.automod.util;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class Stats {
    private Stats() {}
    public static int mined = 0;
    public static int sold = 0;
    public static String currentOre = "-";
    private static final ArrayDeque<String> LOG = new ArrayDeque<>();

    public static void log(String s) {
        String line = "[" + LocalDateTime.now().withNano(0) + "] " + s;
        LOG.addLast(line);
        while (LOG.size() > 200) LOG.removeFirst();
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("automod-sell.log"),
                    line + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {}
    }

    public static List<String> lastLog(int n) {
        List<String> all = new ArrayList<>(LOG);
        return all.subList(Math.max(0, all.size() - n), all.size());
    }
}
