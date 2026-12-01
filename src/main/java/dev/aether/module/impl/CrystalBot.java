package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.Friends;
import dev.aether.util.InvUtil;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Basic crystal bot: places crystals on obsidian/bedrock next to the nearest enemy and breaks them. It does NOT calculate damage,
 * so pair it with AutoTotem and AutoGap, and keep Stop Below HP sensible. You move yourself.
 */
public class CrystalBot extends ClientModule {
    private final NumberSetting range = add(new NumberSetting("Target Range", 9, 4, 14, 1));
    private final NumberSetting placeDelay = add(new NumberSetting("Place Delay (ticks)", 2, 0, 10, 1));
    private final NumberSetting breakDelay = add(new NumberSetting("Break Delay (ticks)", 1, 0, 10, 1));
    private final NumberSetting stopHp = add(new NumberSetting("Stop Below HP", 8, 0, 19, 1));
    private final BoolSetting rotate = add(new BoolSetting("Look At Targets", true));
    private int placeCd, breakCd;

    public CrystalBot() { super("CrystalBot", "Basic crystal PvP automation (no damage calc)", Category.COMBAT); }

    private void face(MinecraftClient mc, Vec3d at) {
        if (!rotate.get()) return;
        var p = mc.player; Vec3d eye = p.getEyePos();
        double dx = at.x - eye.x, dy = at.y - eye.y, dz = at.z - eye.z;
        p.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        p.setPitch(MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90f, 90f));
    }

    @Override public void onTick(MinecraftClient mc) {
        if (placeCd > 0) placeCd--;
        if (breakCd > 0) breakCd--;
        var p = mc.player;
        if (mc.currentScreen != null) return;
        if (p.getHealth() <= stopHp.i()) { setEnabled(false); p.sendMessage(Text.literal("[Aether] CrystalBot stopped: low health"), false); return; }

        PlayerEntity t = null; double bd = range.get();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof PlayerEntity o) || o == p || o.isSpectator() || !o.isAlive() || Friends.is(o.getName().getString())) continue;
            double d = p.distanceTo(o);
            if (d < bd) { bd = d; t = o; }
        }
        if (t == null) return;

        // 1) break the closest crystal near the target
        if (breakCd == 0) {
            EndCrystalEntity best = null; double bc = 25;
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof EndCrystalEntity c)) continue;
                double dp = p.getEyePos().squaredDistanceTo(c.getX(), c.getY() + 0.5, c.getZ());
                if (dp > 4.5 * 4.5 || c.distanceTo(t) > 6) continue;
                if (dp < bc) { bc = dp; best = c; }
            }
            if (best != null) {
                face(mc, new Vec3d(best.getX(), best.getY() + 0.5, best.getZ()));
                mc.interactionManager.attackEntity(p, best);
                p.swingHand(Hand.MAIN_HAND);
                breakCd = breakDelay.i();
                return;
            }
        }

        // 2) place a new crystal
        if (placeCd > 0) return;
        int slot = InvUtil.find(mc, s -> s.isOf(Items.END_CRYSTAL));
        if (slot < 0) return;
        BlockPos base = t.getBlockPos();
        BlockPos pick = null; double pd = Double.MAX_VALUE;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 0; dy++) {
            BlockPos bp = base.add(dx, dy, dz);
            Block bl = mc.world.getBlockState(bp).getBlock();
            if (bl != Blocks.OBSIDIAN && bl != Blocks.BEDROCK) continue;
            if (!mc.world.isAir(bp.up()) || !mc.world.isAir(bp.up(2))) continue;
            if (p.getEyePos().squaredDistanceTo(Vec3d.ofCenter(bp)) > 4.5 * 4.5) continue;
            double dt = new Vec3d(t.getX(), t.getY(), t.getZ()).distanceTo(new Vec3d(bp.getX() + 0.5, bp.getY() + 1, bp.getZ() + 0.5));
            if (dt < 1.2 || dt > 3.6) continue;
            if (!mc.world.getOtherEntities(null, new Box(bp.up()).stretch(0, 1, 0)).isEmpty()) continue;
            if (dt < pd) { pd = dt; pick = bp; }
        }
        if (pick == null) return;
        InvUtil.select(mc, slot);
        face(mc, Vec3d.ofCenter(pick).add(0, 0.5, 0));
        InvUtil.useBlock(mc, pick, Direction.UP, true);
        placeCd = placeDelay.i();
    }
}
