package pl.automod.bot;

import net.minecraft.client.MinecraftClient;

public abstract class BotTask {
    protected String action = "";
    public abstract String name();
    public abstract boolean shouldStart(MinecraftClient c);
    public abstract void start(MinecraftClient c);
    public abstract TaskResult tick(MinecraftClient c);
    public abstract void cancel(MinecraftClient c);
    public String action() { return action.isEmpty() ? name() : action; }
}
