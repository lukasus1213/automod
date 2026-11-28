package pl.automod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import pl.automod.bot.BotController;
import pl.automod.config.ModConfig;
import pl.automod.gui.AutoModScreen;
import pl.automod.util.Recorder;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class AutoModClient implements ClientModInitializer {
    public static KeyBinding openKey, emergencyKey;
    private static volatile boolean openGuiRequest = false;

    @Override
    public void onInitializeClient() {
        ModConfig.load();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.automod.gui",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.automod"));
        emergencyKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.automod.emergency",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_END, "category.automod"));

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (openKey.wasPressed()) if (c.currentScreen == null) c.setScreen(new AutoModScreen());
            while (emergencyKey.wasPressed()) BotController.emergencyStop();
            if (openGuiRequest) { openGuiRequest = false; c.setScreen(new AutoModScreen()); }
            BotController.tick(c);
            Recorder.tick(c);
        });

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof HandledScreen<?>) {
                ScreenMouseEvents.beforeMouseClick(screen).register((s, mx, my, button) -> Recorder.onClick(s, button));
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(literal("automod")
                        .executes(ctx -> { openGuiRequest = true; return 1; })
                        .then(literal("start").executes(ctx -> { BotController.start(); return 1; }))
                        .then(literal("stop").executes(ctx -> { BotController.stop("komenda /automod stop"); return 1; }))
                        .then(literal("status").executes(ctx -> {
                            for (String l : BotController.statusLines())
                                ctx.getSource().sendFeedback(Text.literal("§a[AutoMod] §f" + l));
                            return 1;
                        }))
                        .then(literal("sell").executes(ctx -> { BotController.startOneShot(BotController.SELL); return 1; }))
                        .then(literal("reload").executes(ctx -> {
                            ModConfig.load();
                            ctx.getSource().sendFeedback(Text.literal("§a[AutoMod] §fKonfiguracja przeładowana."));
                            return 1;
                        }))));
    }
}
