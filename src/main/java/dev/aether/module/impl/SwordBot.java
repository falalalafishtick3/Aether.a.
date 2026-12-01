package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.Friends;
import dev.aether.util.InvUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.Random;

/** Basic sword-fight bot: chases the nearest enemy player, strafes, jumps over obstacles and swings at full cooldown. */
public class SwordBot extends ClientModule {
    private static final String[] TIERS = {"netherite", "diamond", "iron", "stone", "golden", "wooden"};
    private final NumberSetting range = add(new NumberSetting("Chase Range", 30, 6, 80, 2));
    private final NumberSetting attackRange = add(new NumberSetting("Attack Range", 3.1, 2.5, 4.0, 0.1));
    private final NumberSetting cooldown = add(new NumberSetting("Cooldown %", 92, 50, 100, 1));
    private final BoolSetting strafe = add(new BoolSetting("Strafe", true));
    private final NumberSetting stopHp = add(new NumberSetting("Stop Below HP", 6, 0, 19, 1));
    private final Random rng = new Random();
    private int strafeT; private boolean left;

    public SwordBot() { super("SwordBot", "Basic automatic sword fighter", Category.COMBAT); }

    private void release(MinecraftClient mc) {
        var o = mc.options;
        o.forwardKey.setPressed(false); o.leftKey.setPressed(false); o.rightKey.setPressed(false); o.sprintKey.setPressed(false); o.jumpKey.setPressed(false);
    }
    @Override public void onDisable() { release(MinecraftClient.getInstance()); }

    private static int score(ItemStack s) {
        if (!s.isIn(ItemTags.SWORDS)) return -1;
        String id = Registries.ITEM.getId(s.getItem()).getPath();
        for (int i = 0; i < TIERS.length; i++) if (id.startsWith(TIERS[i])) return TIERS.length - i;
        return 0;
    }

    @Override public void onTick(MinecraftClient mc) {
        var p = mc.player;
        if (mc.currentScreen != null) { release(mc); return; }
        if (p.getHealth() <= stopHp.i()) { setEnabled(false); p.sendMessage(Text.literal("[Aether] SwordBot stopped: low health"), false); return; }
        PlayerEntity t = null; double best = range.get();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof PlayerEntity o) || o == p || o.isSpectator() || !o.isAlive() || Friends.is(o.getName().getString())) continue;
            double d = p.distanceTo(o);
            if (d < best) { best = d; t = o; }
        }
        if (t == null) { release(mc); return; }

        int sw = -1, bs = -1;
        for (int i = 0; i < 9; i++) { int sc = score(p.getInventory().getStack(i)); if (sc > bs) { bs = sc; sw = i; } }
        if (sw >= 0) InvUtil.select(mc, sw);

        Vec3d eye = p.getEyePos(), tc = new Vec3d(t.getX(), t.getY() + t.getHeight() * 0.6, t.getZ());
        double dx = tc.x - eye.x, dy = tc.y - eye.y, dz = tc.z - eye.z;
        float wantYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float wantPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -90f, 90f);
        p.setYaw(p.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - p.getYaw()), -45f, 45f));
        p.setPitch(p.getPitch() + MathHelper.clamp(wantPitch - p.getPitch(), -30f, 30f));

        double d = best;
        var o = mc.options;
        o.forwardKey.setPressed(d > 2.4);
        o.sprintKey.setPressed(d > 4.0);
        o.jumpKey.setPressed(p.horizontalCollision && p.isOnGround());
        if (strafe.get() && d < 5) {
            if (--strafeT <= 0) { strafeT = 12 + rng.nextInt(20); left = rng.nextBoolean(); }
            o.leftKey.setPressed(left); o.rightKey.setPressed(!left);
        } else { o.leftKey.setPressed(false); o.rightKey.setPressed(false); }

        if (d <= attackRange.get() && p.getAttackCooldownProgress(0f) >= cooldown.f() / 100f) {
            mc.interactionManager.attackEntity(p, t);
            p.swingHand(Hand.MAIN_HAND);
        }
    }
}
