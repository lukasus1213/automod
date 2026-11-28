package pl.automod.bot;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import pl.automod.config.ModConfig;
import pl.automod.util.InvUtil;
import pl.automod.util.Msg;
import pl.automod.util.Nav;

public class FoodTask extends BotTask {
    private static final int FOOD_SLOT = 8;
    private long cooldownUntil = 0, nextNoFoodWarn = 0;
    private long startTick;
    private int startFood, startCount;
    private String foodId = "";

    @Override public String name() { return "Auto Food"; }

    @Override
    public boolean shouldStart(MinecraftClient c) {
        ModConfig cfg = ModConfig.I;
        ClientPlayerEntity p = c.player;
        if (!cfg.foodEnabled || BotController.ticks < cooldownUntil) return false;
        if (p.getHungerManager().getFoodLevel() > cfg.hungerThreshold) return false;
        if (InvUtil.findFood(p) >= 0) return true;
        if (BotController.ticks >= nextNoFoodWarn) {
            nextNoFoodWarn = BotController.ticks + 1200;
            Msg.warn("Jesteś głodny, ale nie mam dozwolonego jedzenia w ekwipunku.");
            if (cfg.stopWhenNoFood) BotController.stop("brak jedzenia");
        }
        return false;
    }

    @Override
    public void start(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        Nav.releaseKeys(c);
        int idx = InvUtil.findFood(p);
        if (idx < 0) { startTick = -1; return; }
        if (idx < 9) p.getInventory().selectedSlot = idx;
        else {
            c.interactionManager.clickSlot(p.playerScreenHandler.syncId, idx, FOOD_SLOT, SlotActionType.SWAP, p);
            p.getInventory().selectedSlot = FOOD_SLOT;
        }
        ItemStack s = p.getInventory().getStack(p.getInventory().selectedSlot);
        foodId = InvUtil.id(s);
        startCount = s.getCount();
        startFood = p.getHungerManager().getFoodLevel();
        startTick = BotController.ticks;
        action = "Jedzenie: " + foodId.replace("minecraft:", "");
        safeLook(c);
    }

    private static boolean risky(BlockState st) {
        return st.hasBlockEntity() || st.isIn(BlockTags.DOORS) || st.isIn(BlockTags.TRAPDOORS)
                || st.isIn(BlockTags.BUTTONS) || st.isIn(BlockTags.FENCE_GATES)
                || st.isOf(Blocks.CRAFTING_TABLE) || st.isOf(Blocks.ANVIL) || st.isOf(Blocks.LEVER);
    }

    /** Celuje tak, by prawy przycisk nie aktywował bloku (drzwi, skrzynia...). */
    private void safeLook(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        for (float pitch : new float[]{-90f, 90f, 0f}) {
            Vec3d dir = Vec3d.fromPolar(pitch, p.getYaw());
            Vec3d eye = p.getEyePos();
            BlockHitResult hit = c.world.raycast(new RaycastContext(eye, eye.add(dir.multiply(4.5)),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
            if (hit.getType() == HitResult.Type.MISS || !risky(c.world.getBlockState(hit.getBlockPos()))) {
                p.setPitch(pitch);
                return;
            }
        }
    }

    @Override
    public TaskResult tick(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        if (startTick < 0) { cooldownUntil = BotController.ticks + 200; return TaskResult.FAILED; }
        long elapsed = BotController.ticks - startTick;
        ItemStack held = p.getInventory().getStack(p.getInventory().selectedSlot);
        boolean consumed = !InvUtil.id(held).equals(foodId) || held.getCount() < startCount;
        int food = p.getHungerManager().getFoodLevel();

        if (food > startFood || consumed) {
            c.options.useKey.setPressed(false);
            return TaskResult.DONE;
        }
        if (elapsed > 100) {
            c.options.useKey.setPressed(false);
            cooldownUntil = BotController.ticks + 600;
            Msg.warn("Jedzenie nie powiodło się (" + foodId + "). Ponowię za 30 s.");
            return TaskResult.FAILED;
        }
        c.options.useKey.setPressed(true);
        return TaskResult.RUNNING;
    }

    @Override
    public void cancel(MinecraftClient c) { c.options.useKey.setPressed(false); }
}
