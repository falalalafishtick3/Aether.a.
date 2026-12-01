package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Boat flight that ignores blocks (client side). Servers may rubber-band or kick; Lava Protection stops you sinking into lava. */
public class BoatNoClip extends ClientModule {
    private final NumberSetting speed = add(new NumberSetting("Speed (b/s)", 40, 5, 320, 5));
    private final NumberSetting vSpeed = add(new NumberSetting("Vertical Speed (b/s)", 20, 2, 120, 2));
    private final BoolSetting lavaProtect = add(new BoolSetting("Lava Protection", true));
    private Entity last;

    public BoatNoClip() { super("BoatNoClip", "Fly boats through blocks", Category.MOVEMENT); }

    @Override public void onDisable() { if (last != null) last.noClip = false; last = null; }

    @Override public void onTick(MinecraftClient mc) {
        var p = mc.player;
        Entity v = p.getVehicle();
        if (!(v instanceof AbstractBoatEntity)) { if (last != null) { last.noClip = false; last = null; } return; }
        last = v; v.noClip = true;
        float yaw = p.getYaw() * (float) (Math.PI / 180.0);
        Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d h = Vec3d.ZERO;
        if (mc.options.forwardKey.isPressed()) h = h.add(fwd);
        if (mc.options.backKey.isPressed()) h = h.subtract(fwd);
        if (mc.options.rightKey.isPressed()) h = h.add(right);
        if (mc.options.leftKey.isPressed()) h = h.subtract(right);
        if (h.lengthSquared() > 1e-6) h = h.normalize().multiply(speed.get() / 20.0);
        double y = 0;
        if (mc.options.jumpKey.isPressed()) y += vSpeed.get() / 20.0;
        if (mc.options.sneakKey.isPressed()) y -= vSpeed.get() / 20.0;
        if (lavaProtect.get() && y <= 0) {
            BlockPos below = v.getBlockPos().down();
            if (mc.world.getBlockState(below).isOf(Blocks.LAVA) || mc.world.getBlockState(v.getBlockPos()).isOf(Blocks.LAVA)) y = Math.max(y, 0.2);
        }
        v.setVelocity(h.x, y, h.z);
    }
}
