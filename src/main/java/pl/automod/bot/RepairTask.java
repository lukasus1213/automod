package pl.automod.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import pl.automod.config.ModConfig;
import pl.automod.util.GuiSequence;
import pl.automod.util.InvUtil;
import pl.automod.util.Msg;
import pl.automod.util.Nav;

public class RepairTask extends BotTask {
    private long cooldownUntil = 0;
    private int failures = 0;
    private GuiSequence seq;
    private int slot = -1, damageBefore;

    @Override public String name() { return "Auto Repair"; }

    @Override
    public boolean shouldStart(MinecraftClient c) {
        ModConfig cfg = ModConfig.I;
        if (!cfg.repairEnabled || BotController.ticks < cooldownUntil) return false;
        ClientPlayerEntity p = c.player;
        int idx = InvUtil.findBestPickaxe(p, null, 1);
        if (idx < 0) return false;
        ItemStack s = p.getInventory().getStack(idx);
        return s.isDamageable() && InvUtil.percent(s) <= cfg.repairPercent;
    }

    @Override
    public void start(MinecraftClient c) {
        ModConfig cfg = ModConfig.I;
        Nav.releaseKeys(c);
        slot = InvUtil.findBestPickaxe(c.player, null, 1);
        damageBefore = slot >= 0 ? c.player.getInventory().getStack(slot).getDamage() : 0;
        seq = new GuiSequence(cfg.repairCommand, cfg.repairSlots, cfg.repairTitle, cfg.clickDelay);
        action = "Naprawa kilofa";
    }

    @Override
    public TaskResult tick(MinecraftClient c) {
        TaskResult r = seq.tick(c);
        if (r == TaskResult.RUNNING) return r;
        ClientPlayerEntity p = c.player;
        boolean ok = false;
        if (r == TaskResult.DONE && slot >= 0) {
            ItemStack after = p.getInventory().getStack(slot);
            ok = InvUtil.isPickaxe(after) && after.getDamage() < damageBefore;
        }
        if (ok) {
            failures = 0;
            Msg.info("Kilof naprawiony.");
            return TaskResult.DONE;
        }
        failures++;
        cooldownUntil = BotController.ticks + 1200;
        String why = seq.error != null ? " (" + seq.error + ")" : "";
        if (failures >= 3) {
            cooldownUntil = BotController.ticks + 12000;
            Msg.warn("Naprawa niemożliwa – 3 nieudane próby" + why + ". Sprawdź sloty/komendę w zakładce Auto Repair.");
        } else {
            Msg.warn("Naprawa nieudana " + failures + "/3" + why);
        }
        return TaskResult.FAILED;
    }

    @Override
    public void cancel(MinecraftClient c) { if (seq != null) seq.abort(c); }
}
