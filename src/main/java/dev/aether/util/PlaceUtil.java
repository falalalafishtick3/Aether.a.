package dev.aether.util;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class PlaceUtil {
    /** Place the block in your main hand at {@code pos} by clicking any solid neighbour. @return true if a click was sent. */
    public static boolean place(MinecraftClient mc, BlockPos pos, boolean swing) {
        var w = mc.world;
        if (!w.getBlockState(pos).isReplaceable()) return false;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            BlockState s = w.getBlockState(n);
            if (s.isAir() || s.isReplaceable()) continue;
            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(n)) > 36) continue;
            InvUtil.useBlock(mc, n, d.getOpposite(), swing);
            return true;
        }
        return false;
    }
}
