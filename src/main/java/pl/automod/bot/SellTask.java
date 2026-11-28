package pl.automod.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import pl.automod.config.ModConfig;
import pl.automod.util.GuiSequence;
import pl.automod.util.InvUtil;
import pl.automod.util.Msg;
import pl.automod.util.Nav;
import pl.automod.util.Stats;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class SellTask extends BotTask {
    public boolean forced = false;
    private final Deque<ModConfig.SellEntry> queue = new ArrayDeque<>();
    private ModConfig.SellEntry cur;
    private GuiSequence seq;
    private int before;
    private boolean anyFail;
    private long cooldownUntil = 0, nextWarn = 0;
    private int failures = 0;

    @Override public String name() { return "Auto Sell"; }

    private List<ModConfig.SellEntry> plan(ClientPlayerEntity p, boolean all) {
        ModConfig cfg = ModConfig.I;
        boolean full = cfg.sellOnFull && InvUtil.isFull(p);
        List<ModConfig.SellEntry> out = new ArrayList<>();
        for (ModConfig.SellEntry e : cfg.sellEntries) {
            if (!e.enabled || e.slots == null || e.slots.isEmpty()) continue;
            String id = ModConfig.norm(e.item);
            if (cfg.isProtected(id)) continue;
            int n = InvUtil.count(p, id);
            if (n <= 0) continue;
            if (all || full || n >= e.threshold) out.add(e);
        }
        return out;
    }

    @Override
    public boolean shouldStart(MinecraftClient c) {
        ModConfig cfg = ModConfig.I;
        if (!cfg.sellEnabled || BotController.ticks < cooldownUntil) return false;
        ClientPlayerEntity p = c.player;
        if (!plan(p, false).isEmpty()) return true;
        if (cfg.sellOnFull && InvUtil.isFull(p) && BotController.ticks >= nextWarn) {
            nextWarn = BotController.ticks + 1200;
            Msg.warn("Ekwipunek pełny, ale brak skonfigurowanych przedmiotów do sprzedaży (sloty GUI).");
            if (cfg.stopWhenFullAndSellFails) BotController.stop("pełny ekwipunek i brak konfiguracji sprzedaży");
        }
        return false;
    }

    @Override
    public void start(MinecraftClient c) {
        Nav.releaseKeys(c);
        queue.clear();
        queue.addAll(plan(c.player, forced));
        forced = false;
        anyFail = false; cur = null; seq = null;
        action = "Sprzedaż";
        if (queue.isEmpty()) Msg.info("Brak przedmiotów do sprzedaży (sprawdź sloty i progi).");
    }

    @Override
    public TaskResult tick(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        ModConfig cfg = ModConfig.I;
        if (seq == null) {
            cur = queue.poll();
            if (cur == null) return finish(c);
            before = InvUtil.count(p, ModConfig.norm(cur.item));
            seq = new GuiSequence(cfg.sellCommand, cur.slots, cfg.shopTitle, cfg.clickDelay);
            action = "Sprzedaż: " + cur.item.replace("minecraft:", "");
        }
        TaskResult r = seq.tick(c);
        if (r == TaskResult.RUNNING) return r;
        int after = InvUtil.count(p, ModConfig.norm(cur.item));
        if (r == TaskResult.DONE && after < before) {
            int sold = before - after;
            Stats.sold += sold;
            Stats.log("Sprzedano " + sold + "x " + cur.item);
        } else {
            anyFail = true;
            String why = seq.error != null ? ": " + seq.error : " (liczba przedmiotów nie zmalała)";
            Stats.log("NIEUDANA sprzedaż " + cur.item + why);
            Msg.warn("Nieudana sprzedaż " + cur.item + why);
        }
        seq = null;
        return TaskResult.RUNNING;
    }

    private TaskResult finish(MinecraftClient c) {
        ModConfig cfg = ModConfig.I;
        if (anyFail) {
            failures++;
            cooldownUntil = BotController.ticks + Math.min(6000L, 600L * failures);
            if (InvUtil.isFull(c.player) && failures >= 3 && cfg.stopWhenFullAndSellFails)
                BotController.stop("sprzedaż nie działa, a ekwipunek jest pełny");
        } else failures = 0;
        return TaskResult.DONE;
    }

    @Override
    public void cancel(MinecraftClient c) { if (seq != null) seq.abort(c); }
}
