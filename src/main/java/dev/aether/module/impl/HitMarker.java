package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Small X around your crosshair when you attack something. */
public class HitMarker extends ClientModule {
    private final NumberSetting size = add(new NumberSetting("Size", 6, 3, 14, 1));
    private final NumberSetting ms = add(new NumberSetting("Duration (ms)", 250, 100, 1000, 25));
    private boolean was;
    private long hitAt;

    public HitMarker() { super("HitMarker", "Crosshair X when you hit", Category.HUD); }

    @Override public void onTick(MinecraftClient mc) {
        boolean down = mc.currentScreen == null && mc.options.attackKey.isPressed();
        if (down && !was && mc.crosshairTarget instanceof EntityHitResult r && r.getEntity() instanceof LivingEntity) hitAt = System.currentTimeMillis();
        was = down;
    }

    @Override public void onHud(DrawContext g, RenderTickCounter tc) {
        long age = System.currentTimeMillis() - hitAt;
        if (age > ms.i()) return;
        float f = 1f - age / (float) ms.i();
        int a = (int) (255 * f);
        int col = (a << 24) | 0xFFFFFF;
        int cx = g.getScaledWindowWidth() / 2, cy = g.getScaledWindowHeight() / 2, s = size.i();
        for (int i = 3; i <= s; i++) {
            g.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, col);
            g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, col);
            g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, col);
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, col);
        }
    }
}
