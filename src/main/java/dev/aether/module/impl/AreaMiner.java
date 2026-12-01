package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.InvUtil;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Mines every block inside a box you select with .area pos1 / .area pos2 (within reach; walk along it yourself). */
public class AreaMiner extends ClientModule {
    public static BlockPos p1, p2;
    private final BoolSetting topDown = add(new BoolSetting("Top Layer First", true));
    private final NumberSetting reach = add(new NumberSetting("Reach", 4.5, 2, 5.5, 0.1));
    private final BoolSetting rotate = add(new BoolSetting("Look At Block", true));
    private final BoolSetting autoTool = add(new BoolSetting("Auto Tool", true));
    private BlockPos current;
    private boolean warned;

    public AreaMiner() { super("AreaMiner", "Mine a selected area (.area pos1 / pos2)", Category.WORLD); }

    @Override public void onEnable() { warned = false; current = null; }

    @Override public void onTick(MinecraftClient mc) {
        var p = mc.player;
        if (p1 == null || p2 == null) {
            if (!warned) { warned = true; p.sendMessage(Text.literal("[Aether] AreaMiner: set the area first with .area pos1 and .area pos2"), false); }
            return;
        }
        int x0 = Math.min(p1.getX(), p2.getX()), x1 = Math.max(p1.getX(), p2.getX());
        int y0 = Math.min(p1.getY(), p2.getY()), y1 = Math.max(p1.getY(), p2.getY());
        int z0 = Math.min(p1.getZ(), p2.getZ()), z1 = Math.max(p1.getZ(), p2.getZ());
        Vec3d eye = p.getEyePos();
        int r = (int) Math.ceil(reach.get());
        BlockPos pb = p.getBlockPos();
        BlockPos best = null; double bestKey = Double.MAX_VALUE;
        for (int x = Math.max(x0, pb.getX() - r); x <= Math.min(x1, pb.getX() + r); x++)
            for (int z = Math.max(z0, pb.getZ() - r); z <= Math.min(z1, pb.getZ() + r); z++)
                for (int y = Math.max(y0, pb.getY() - r); y <= Math.min(y1, pb.getY() + r + 1); y++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    BlockState st = mc.world.getBlockState(bp);
                    if (st.isAir() || !st.getFluidState().isEmpty() || st.getHardness(mc.world, bp) < 0) continue;
                    double d = eye.squaredDistanceTo(Vec3d.ofCenter(bp));
                    if (d > reach.get() * reach.get()) continue;
                    double key = (topDown.get() ? -y * 1000.0 : 0) + d;
                    if (key < bestKey) { bestKey = key; best = bp; }
                }
        if (best == null) { current = null; return; }

        Vec3d c = Vec3d.ofCenter(best);
        if (rotate.get()) {
            double dx = c.x - eye.x, dy = c.y - eye.y, dz = c.z - eye.z;
            p.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
            p.setPitch(MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90f, 90f));
        }
        if (autoTool.get()) {
            BlockState st = mc.world.getBlockState(best);
            int bestSlot = InvUtil.selected(mc); float bs = p.getInventory().getStack(bestSlot).getMiningSpeedMultiplier(st);
            for (int i = 0; i < 9; i++) { float sp = p.getInventory().getStack(i).getMiningSpeedMultiplier(st); if (sp > bs + 0.01f) { bs = sp; bestSlot = i; } }
            InvUtil.select(mc, bestSlot);
        }
        Direction face = Direction.getFacing(eye.x - c.x, eye.y - c.y, eye.z - c.z);
        if (!best.equals(current)) { current = best; mc.interactionManager.attackBlock(best, face); }
        else mc.interactionManager.updateBlockBreakingProgress(best, face);
        p.swingHand(Hand.MAIN_HAND);
    }
}
