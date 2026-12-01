package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Fixes "ghost blocks" (your client shows a block the server rejected, or the other way round) by asking the server to
 * re-send the block state: an abort-destroy packet for a block you're not mining makes vanilla servers resync it.
 */
public class AntiGhostBlock extends ClientModule {
    private final NumberSetting interval = add(new NumberSetting("Interval (ticks)", 8, 2, 40, 1));
    private final BoolSetting neighbours = add(new BoolSetting("Include Neighbours", true));
    private int t;

    public AntiGhostBlock() { super("AntiGhostBlock", "Resyncs blocks around what you build/mine", Category.WORLD); }

    @Override public void onTick(MinecraftClient mc) {
        if (++t % interval.i() != 0 || mc.getNetworkHandler() == null || mc.currentScreen != null) return;
        if (!(mc.options.useKey.isPressed() || mc.options.attackKey.isPressed())) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = h.getBlockPos();
        resync(mc, pos);
        if (neighbours.get()) for (Direction d : Direction.values()) resync(mc, pos.offset(d));
    }

    private void resync(MinecraftClient mc, BlockPos pos) {
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK, pos, Direction.UP));
    }
}
