package pl.automod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class ModConfig {
    public static ModConfig I = new ModConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // --- mining ---
    public boolean miningEnabled = true;
    public List<String> ores = new ArrayList<>(List.of(
            "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore",
            "minecraft:gold_ore", "minecraft:deepslate_gold_ore",
            "minecraft:iron_ore", "minecraft:deepslate_iron_ore",
            "minecraft:coal_ore", "minecraft:copper_ore", "minecraft:redstone_ore",
            "minecraft:lapis_ore", "minecraft:emerald_ore"));
    public int radius = 24;
    public boolean onlyExposed = false;

    // --- food ---
    public boolean foodEnabled = true;
    public int hungerThreshold = 14;
    public boolean stopWhenNoFood = false;
    /** puste = każde bezpieczne jedzenie */
    public List<String> allowedFood = new ArrayList<>(List.of(
            "minecraft:cooked_beef", "minecraft:cooked_porkchop", "minecraft:cooked_mutton",
            "minecraft:cooked_chicken", "minecraft:bread", "minecraft:baked_potato"));

    // --- repair ---
    public boolean repairEnabled = true;
    public int repairPercent = 30;
    public String repairCommand = "repair";
    public String repairTitle = "";
    public List<Integer> repairSlots = new ArrayList<>();

    // --- sell ---
    public boolean sellEnabled = true;
    public boolean sellOnFull = true;
    public boolean stopWhenFullAndSellFails = true;
    public String sellCommand = "sklep";
    public String shopTitle = "";
    public int clickDelay = 10;
    public List<SellEntry> sellEntries = new ArrayList<>();
    public List<String> protectedItems = new ArrayList<>(List.of(
            "minecraft:golden_apple", "minecraft:enchanted_golden_apple",
            "minecraft:totem_of_undying", "minecraft:elytra",
            "minecraft:diamond_pickaxe", "minecraft:netherite_pickaxe"));

    // --- misc ---
    public int minHealth = 6;

    public static class SellEntry {
        public String item;
        public boolean enabled = true;
        public int threshold = 64;
        public List<Integer> slots = new ArrayList<>();
        public SellEntry() {}
        public SellEntry(String item) { this.item = item; }
    }

    public static String norm(String id) {
        id = id.trim().toLowerCase();
        return id.contains(":") ? id : "minecraft:" + id;
    }

    public boolean isProtected(String id) {
        for (String s : protectedItems) if (norm(s).equals(id)) return true;
        return false;
    }

    private static void defaults(ModConfig c) {
        if (c.ores == null) c.ores = new ArrayList<>();
        if (c.allowedFood == null) c.allowedFood = new ArrayList<>();
        if (c.protectedItems == null) c.protectedItems = new ArrayList<>();
        if (c.repairSlots == null) c.repairSlots = new ArrayList<>();
        if (c.sellEntries == null) c.sellEntries = new ArrayList<>();
        if (c.sellEntries.isEmpty()) {
            for (String s : new String[]{"diamond", "raw_gold", "gold_ingot", "raw_iron", "iron_ingot",
                    "coal", "raw_copper", "redstone", "lapis_lazuli", "emerald", "ancient_debris"})
                c.sellEntries.add(new SellEntry("minecraft:" + s));
        }
        for (SellEntry e : c.sellEntries) if (e.slots == null) e.slots = new ArrayList<>();
        c.radius = Math.max(4, Math.min(64, c.radius));
        c.hungerThreshold = Math.max(1, Math.min(19, c.hungerThreshold));
        c.repairPercent = Math.max(1, Math.min(95, c.repairPercent));
        c.clickDelay = Math.max(2, Math.min(100, c.clickDelay));
    }

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("automod.json"); }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                ModConfig c = GSON.fromJson(Files.readString(p), ModConfig.class);
                if (c != null) I = c;
            }
        } catch (Exception e) {
            System.err.println("[AutoMod] Błąd wczytywania configu: " + e);
        }
        defaults(I);
        save();
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(I));
        } catch (Exception e) {
            System.err.println("[AutoMod] Błąd zapisu configu: " + e);
        }
    }
}
