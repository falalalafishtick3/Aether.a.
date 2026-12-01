package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.PlaceUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Hold right-click with a block: places it where your crosshair points even if it's empty air (needs a neighbouring block). */
public class EasyPlace extends ClientModule {
    private final NumberSetting reach = add(new NumberSetting("Reach", 4.5, 2, 5, 0.1));
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 3, 1, 10, 1));
    private int cd;

    public EasyPlace() { super("EasyPlace", "Place blocks in empty air at your crosshair", Category.WORLD); }

    @Override public void onTick(MinecraftClient mc) {
        if (cd > 0) { cd--; return; }
        var p = mc.player;
        if (mc.currentScreen != null || !mc.options.useKey.isPressed() || !(p.getMainHandStack().getItem() instanceof BlockItem)) return;
        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) return;   // vanilla handles normal placing
        Vec3d at = p.getEyePos().add(p.getRotationVec(1.0f).multiply(reach.get()));
        if (PlaceUtil.place(mc, BlockPos.ofFloored(at), true)) cd = delay.i();
    }
}
