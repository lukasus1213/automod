package pl.automod.util;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import pl.automod.config.ModConfig;

import java.util.Set;

public final class InvUtil {
    private InvUtil() {}

    private static final Set<String> BAD_FOOD = Set.of(
            "minecraft:rotten_flesh", "minecraft:spider_eye", "minecraft:poisonous_potato",
            "minecraft:pufferfish", "minecraft:chorus_fruit", "minecraft:golden_apple",
            "minecraft:enchanted_golden_apple", "minecraft:suspicious_stew", "minecraft:chicken");

    public static String id(ItemStack s) { return Registries.ITEM.getId(s.getItem()).toString(); }

    public static boolean isPickaxe(ItemStack s) { return !s.isEmpty() && s.isIn(ItemTags.PICKAXES); }

    public static int count(ClientPlayerEntity p, String itemId) {
        int n = 0;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isEmpty() && id(s).equals(itemId)) n += s.getCount();
        }
        return n;
    }

    public static int usedSlots(ClientPlayerEntity p) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (!p.getInventory().getStack(i).isEmpty()) n++;
        return n;
    }

    public static boolean isFull(ClientPlayerEntity p) { return usedSlots(p) >= 36; }

    public static int remaining(ItemStack s) { return s.isDamageable() ? s.getMaxDamage() - s.getDamage() : Integer.MAX_VALUE; }

    public static int percent(ItemStack s) {
        if (!s.isDamageable() || s.getMaxDamage() <= 0) return 100;
        return 100 * (s.getMaxDamage() - s.getDamage()) / s.getMaxDamage();
    }

    /** Indeks (0..35) najlepszego kilofa dla bloku (null = ogólnie najlepszy), lub -1. */
    public static int findBestPickaxe(ClientPlayerEntity p, BlockState st, int minRemaining) {
        int best = -1;
        double bestScore = -1;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (!isPickaxe(s) || remaining(s) < minRemaining) continue;
            BlockState ref = st != null ? st : Blocks.DIAMOND_ORE.getDefaultState();
            double score = s.getMiningSpeedMultiplier(ref) + (s.isSuitableFor(ref) ? 1000 : 0)
                    + Math.min(remaining(s), 5000) / 10000.0;
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return best;
    }

    /** Ustawia najlepszy kilof w ręce. false = brak sprawnego kilofa. */
    public static boolean selectPickaxe(MinecraftClient c, BlockState st) {
        ClientPlayerEntity p = c.player;
        int idx = findBestPickaxe(p, st, 3);
        if (idx < 0) return false;
        PlayerInventory inv = p.getInventory();
        if (idx < 9) { inv.selectedSlot = idx; return true; }
        if (c.currentScreen != null) return false;
        c.interactionManager.clickSlot(p.playerScreenHandler.syncId, idx, 0, SlotActionType.SWAP, p);
        inv.selectedSlot = 0;
        return true;
    }

    public static boolean isFood(ItemStack s) { return !s.isEmpty() && s.contains(DataComponentTypes.FOOD); }

    /** Indeks (0..35) najlepszego dozwolonego jedzenia lub -1. */
    public static int findFood(ClientPlayerEntity p) {
        ModConfig cfg = ModConfig.I;
        int best = -1, bestNut = -1;
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (!isFood(s)) continue;
            String id = id(s);
            if (cfg.isProtected(id)) continue;
            if (cfg.allowedFood.isEmpty()) {
                if (BAD_FOOD.contains(id)) continue;
            } else {
                boolean ok = false;
                for (String a : cfg.allowedFood) if (ModConfig.norm(a).equals(id)) { ok = true; break; }
                if (!ok) continue;
            }
            FoodComponent f = s.get(DataComponentTypes.FOOD);
            int nut = f == null ? 0 : f.nutrition();
            if (nut > bestNut) { bestNut = nut; best = i; }
        }
        return best;
    }
}
