package pl.automod.bot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import pl.automod.config.ModConfig;
import pl.automod.util.InvUtil;
import pl.automod.util.Msg;
import pl.automod.util.Nav;
import pl.automod.util.Stats;

import java.util.*;

public class MiningTask extends BotTask {
    private final Set<Block> ores = new HashSet<>();
    private final Map<BlockPos, Long> blacklist = new HashMap<>();
    private BlockPos target;
    private int mineTicks;

    // skan przyrostowy (budżet na tick, żeby nie blokować gry)
    private boolean scanning;
    private BlockPos scanCenter, best;
    private double bestScore;
    private long cursor, nextScan;

    // zbieranie dropów
    private BlockPos lastMined;
    private long collectUntil;

    // eksploracja
    private Vec3d exploreGoal;
    private long exploreUntil;

    @Override public String name() { return "Auto Mining"; }

    @Override
    public boolean shouldStart(MinecraftClient c) {
        return ModConfig.I.miningEnabled && !ModConfig.I.ores.isEmpty();
    }

    @Override
    public void start(MinecraftClient c) {
        ores.clear();
        for (String id : ModConfig.I.ores) {
            Identifier ident = Identifier.tryParse(ModConfig.norm(id));
            if (ident == null) continue;
            Block b = Registries.BLOCK.get(ident);
            if (b != Blocks.AIR) ores.add(b);
        }
        target = null; scanning = false; nextScan = 0; collectUntil = 0; exploreGoal = null;
        Nav.reset();
        action = "Szukanie rud";
    }

    @Override
    public void cancel(MinecraftClient c) {
        Nav.releaseKeys(c);
        target = null; scanning = false;
        Stats.currentOre = "-";
    }

    private void blacklistTarget(MinecraftClient c) {
        if (target != null) blacklist.put(target, BotController.ticks + 6000);
        target = null; mineTicks = 0;
        Nav.releaseKeys(c);
        Nav.reset();
        Stats.currentOre = "-";
    }

    private void scanStep(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        World w = c.world;
        ModConfig cfg = ModConfig.I;
        if (!scanning) {
            scanning = true; scanCenter = p.getBlockPos(); cursor = 0; best = null; bestScore = Double.MAX_VALUE;
            blacklist.values().removeIf(t -> t < BotController.ticks);
        }
        int R = cfg.radius, side = 2 * R + 1;
        long total = (long) side * side * side;
        int budget = 6000;
        while (budget-- > 0 && cursor < total) {
            long i = cursor++;
            int x = (int) (i % side) - R;
            int z = (int) ((i / side) % side) - R;
            int y = (int) (i / ((long) side * side)) - R;
            BlockPos bp = scanCenter.add(x, y, z);
            BlockState st = w.getBlockState(bp);
            if (!ores.contains(st.getBlock()) || blacklist.containsKey(bp)) continue;
            if (Nav.nearLava(w, bp)) continue;
            if (cfg.onlyExposed) {
                boolean exposed = false;
                for (Direction d : Direction.values()) if (!Nav.solid(w, bp.offset(d))) { exposed = true; break; }
                if (!exposed) continue;
            }
            double score = x * x + z * z + y * y * 1.5;
            if (score < bestScore) { bestScore = score; best = bp; }
        }
        if (cursor >= total) {
            scanning = false;
            target = best;
            mineTicks = 0;
            nextScan = BotController.ticks + 40;
            Nav.reset();
        }
    }

    private boolean collect(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        if (lastMined == null || InvUtil.isFull(p)) { collectUntil = 0; return false; }
        List<ItemEntity> items = c.world.getEntitiesByClass(ItemEntity.class, new Box(lastMined).expand(6), e -> true);
        ItemEntity near = null;
        double nd = Double.MAX_VALUE;
        for (ItemEntity e : items) {
            double d = e.squaredDistanceTo(p);
            if (d < nd) { nd = d; near = e; }
        }
        if (near == null) { collectUntil = 0; return false; }
        action = "Zbieranie dropów";
        if (nd < 0.6) { Nav.releaseMovement(c); return true; }
        if (Nav.walkToward(c, near.getPos(), BotController.ticks) == Nav.Walk.FAIL) { collectUntil = 0; return false; }
        return true;
    }

    private void explore(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        action = "Eksploracja (brak rud w promieniu)";
        Stats.currentOre = "-";
        if (exploreGoal == null || BotController.ticks > exploreUntil
                || p.getPos().distanceTo(exploreGoal) < 1.5) {
            Direction d = Direction.fromHorizontalDegrees(p.getYaw());
            if (new Random().nextInt(3) == 0) d = d.rotateYClockwise();
            exploreGoal = new Vec3d(p.getX() + d.getOffsetX() * 12, p.getY(), p.getZ() + d.getOffsetZ() * 12);
            exploreUntil = BotController.ticks + 400;
        }
        if (Nav.walkToward(c, exploreGoal, BotController.ticks) == Nav.Walk.FAIL) {
            exploreGoal = null;
            Direction d = Direction.fromHorizontalDegrees(p.getYaw()).rotateYClockwise();
            p.setYaw((float) (Math.atan2(-d.getOffsetX(), d.getOffsetZ()) * 180.0 / Math.PI));
        }
    }

    @Override
    public TaskResult tick(MinecraftClient c) {
        ClientPlayerEntity p = c.player;
        World w = c.world;

        if (collectUntil > BotController.ticks && collect(c)) return TaskResult.RUNNING;

        if (target == null) {
            if (scanning || BotController.ticks >= nextScan) scanStep(c);
            if (target == null) { explore(c); return TaskResult.RUNNING; }
            exploreGoal = null;
        }

        BlockState st = w.getBlockState(target);
        if (st.isAir()) {                       // wykopane
            Stats.mined++;
            lastMined = target;
            collectUntil = BotController.ticks + 60;
            target = null; mineTicks = 0;
            Nav.releaseMovement(c);
            return TaskResult.RUNNING;
        }
        if (!ores.contains(st.getBlock())) { target = null; return TaskResult.RUNNING; }

        Stats.currentOre = Registries.BLOCK.getId(st.getBlock()).getPath();
        Vec3d center = Vec3d.ofCenter(target);
        Vec3d eye = p.getEyePos();

        if (eye.distanceTo(center) <= 4.3) {
            Nav.releaseMovement(c);
            BlockHitResult hit = w.raycast(new RaycastContext(eye, center,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
            BlockPos tb = target;
            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(target)) tb = hit.getBlockPos();
            if (!InvUtil.selectPickaxe(c, w.getBlockState(tb))) {
                BotController.stop("brak sprawnego kilofa (wytrzymałość ≤ 2)");
                return TaskResult.FAILED;
            }
            action = "Kopanie: " + Stats.currentOre;
            if (!Nav.mineBlock(c, tb)) { blacklistTarget(c); return TaskResult.RUNNING; }
            if (++mineTicks > 400) blacklistTarget(c);
        } else {
            action = "Podchodzenie do: " + Stats.currentOre;
            if (Nav.walkToward(c, center, BotController.ticks) == Nav.Walk.FAIL) blacklistTarget(c);
        }
        return TaskResult.RUNNING;
    }
}
