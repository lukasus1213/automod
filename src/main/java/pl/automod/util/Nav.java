package pl.automod.util;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Prosta nawigacja: chodzenie, skakanie, tunelowanie przez przeszkody, kopanie bloków. */
public final class Nav {
    private Nav() {}

    public enum Walk { OK, FAIL }

    private static Vec3d lastPos = Vec3d.ZERO;
    private static long lastCheck = -1;
    private static int stuck = 0;
    private static boolean minedRecently = false;

    public static void reset() { stuck = 0; lastCheck = -1; minedRecently = false; }

    public static void releaseMovement(MinecraftClient c) {
        GameOptions o = c.options;
        o.forwardKey.setPressed(false);
        o.backKey.setPressed(false);
        o.leftKey.setPressed(false);
        o.rightKey.setPressed(false);
        o.jumpKey.setPressed(false);
        o.sneakKey.setPressed(false);
        o.sprintKey.setPressed(false);
    }

    public static void releaseKeys(MinecraftClient c) {
        releaseMovement(c);
        c.options.attackKey.setPressed(false);
        c.options.useKey.setPressed(false);
    }

    private static float approach(float cur, float target, float max) {
        float d = MathHelper.wrapDegrees(target - cur);
        return cur + MathHelper.clamp(d, -max, max);
    }

    /** Obraca gracza w stronę punktu; zwraca pozostałą różnicę yaw. */
    public static float lookAt(ClientPlayerEntity p, Vec3d t, float maxStep) {
        Vec3d eye = p.getEyePos();
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90f;
        float pitch = (float) -(MathHelper.atan2(dy, h) * 180.0 / Math.PI);
        p.setYaw(approach(p.getYaw(), yaw, maxStep));
        p.setPitch(MathHelper.clamp(approach(p.getPitch(), pitch, maxStep), -90f, 90f));
        return Math.abs(MathHelper.wrapDegrees(yaw - p.getYaw()));
    }

    public static boolean solid(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return !s.getCollisionShape(w, p).isEmpty();
    }

    public static boolean lava(World w, BlockPos p) { return w.getFluidState(p).isIn(FluidTags.LAVA); }

    public static boolean nearLava(World w, BlockPos p) {
        if (lava(w, p)) return true;
        for (Direction d : Direction.values()) if (lava(w, p.offset(d))) return true;
        return false;
    }

    public static boolean breakable(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return !s.isAir() && s.getHardness(w, p) >= 0 && !s.hasBlockEntity() && s.getFluidState().isEmpty();
    }

    /** Kopie jeden tick dany blok (wywoływać co tick). */
    public static boolean mineBlock(MinecraftClient c, BlockPos pos) {
        ClientPlayerEntity p = c.player;
        World w = c.world;
        if (!breakable(w, pos) || nearLava(w, pos)) return false;
        releaseMovement(c);
        Vec3d center = Vec3d.ofCenter(pos);
        lookAt(p, center, 70f);
        Vec3d eye = p.getEyePos();
        Direction side = Direction.getFacing(eye.x - center.x, eye.y - center.y, eye.z - center.z);
        InvUtil.selectPickaxe(c, w.getBlockState(pos));
        if (c.interactionManager.updateBlockBreakingProgress(pos, side)) p.swingHand(Hand.MAIN_HAND);
        minedRecently = true;
        return true;
    }

    private static Walk clearOrFail(MinecraftClient c, BlockPos b) {
        return mineBlock(c, b) ? Walk.OK : Walk.FAIL;
    }

    /** Jeden krok w stronę celu. Przeszkody są wykopywane, 1-blokowe stopnie przeskakiwane. */
    public static Walk walkToward(MinecraftClient c, Vec3d goal, long tick) {
        ClientPlayerEntity p = c.player;
        World w = c.world;
        GameOptions o = c.options;
        Vec3d pos = p.getPos();

        if (lastCheck < 0) { lastCheck = tick; lastPos = pos; }
        if (tick - lastCheck >= 30) {
            double moved = pos.distanceTo(lastPos);
            if (moved < 0.4 && !minedRecently) stuck++; else if (moved >= 0.4) stuck = 0;
            lastPos = pos; lastCheck = tick; minedRecently = false;
            if (stuck >= 3) { stuck = 0; releaseMovement(c); return Walk.FAIL; }
        }

        double dx = goal.x - pos.x, dz = goal.z - pos.z, dy = goal.y - pos.y;
        double hd = Math.hypot(dx, dz);
        BlockPos feet = p.getBlockPos();
        boolean down = dy < -1.5, up = dy > 1.5;
        releaseMovement(c);

        if (hd < 0.9) {
            if (down) {
                BlockPos b = feet.down();
                if (solid(w, b)) return clearOrFail(c, b);
            }
            return up ? Walk.FAIL : Walk.OK;
        }

        float yawDiff = lookAt(p, new Vec3d(goal.x, p.getEyeY(), goal.z), 45f);
        boolean aligned = yawDiff < 25f;

        Direction dir = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos ff = feet.offset(dir);   // przed stopami
        BlockPos hf = ff.up();            // przed głową

        if (up) {
            BlockPos h2 = feet.up(2);
            if (solid(w, h2)) return clearOrFail(c, h2);
            if (solid(w, hf)) return clearOrFail(c, hf);
            if (solid(w, hf.up())) return clearOrFail(c, hf.up());
            if (solid(w, ff)) { o.jumpKey.setPressed(true); if (aligned) o.forwardKey.setPressed(true); return Walk.OK; }
            if (aligned) o.forwardKey.setPressed(true);
            return Walk.OK;
        }

        if (solid(w, hf)) return clearOrFail(c, hf);
        if (solid(w, ff)) {
            if (!solid(w, hf.up()) && !solid(w, feet.up(2))) {
                o.jumpKey.setPressed(true);
                if (aligned) o.forwardKey.setPressed(true);
                return Walk.OK;
            }
            return clearOrFail(c, ff);
        }
        BlockPos fl = ff.down();
        if (lava(w, ff) || lava(w, fl)) return Walk.FAIL;
        if (!solid(w, fl) && !down) {
            if (!solid(w, fl.down()) && !solid(w, fl.down(2))) return Walk.FAIL; // zbyt głęboki spadek
        }
        if (aligned) o.forwardKey.setPressed(true);
        return Walk.OK;
    }
}
